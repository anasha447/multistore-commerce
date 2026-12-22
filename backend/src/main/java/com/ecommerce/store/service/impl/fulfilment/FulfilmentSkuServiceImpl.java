package com.ecommerce.store.service.impl.fulfilment;

import com.ecommerce.store.config.fulfilment.Qikink;
import com.ecommerce.store.config.fulfilment.QikinkProperties;
import com.ecommerce.store.dto.request.fulfilment.FulfilmentSkuRequest;
import com.ecommerce.store.dto.response.fulfilment.FulfilmentProductResponse;
import com.ecommerce.store.dto.response.fulfilment.FulfilmentVariantResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.catalog.ProductVariant;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.repository.fulfilment.FulfilmentSkuRepository.Link;
import com.ecommerce.store.repository.fulfilment.FulfilmentSkuRepository.ProductPage;
import com.ecommerce.store.repository.fulfilment.FulfilmentSkuRepository.ProductRow;
import com.ecommerce.store.repository.fulfilment.FulfilmentSkuRepository.VariantRow;
import com.ecommerce.store.repository.fulfilment.FulfilmentSkuRepository;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.fulfilment.FulfilmentSkuService;
import com.ecommerce.store.service.support.Paging;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Owns {@code fulfilment_skus} (ADR-0024). Loaded in every store, so the contract is one list; with Qikink off it is 404. */
@Service
@RequiredArgsConstructor
@Slf4j
class FulfilmentSkuServiceImpl implements FulfilmentSkuService {

	/** Sort fields the page offers, and the columns behind them; the product's creation time breaks ties. */
	private static final Map<String, String> COLUMNS = Map.of("createdAt", "c.created_at", "name", "lower(c.name)");

	private static final int SEARCH = 100;

	private final FulfilmentSkuRepository links;

	private final ProductVariantRepository variants;

	private final ProductRepository products;

	private final AuditService audit;

	private final QikinkProperties settings;

	private final Clock clock;

	@Override
	@Transactional(readOnly = true)
	public Page<FulfilmentProductResponse> products(Boolean complete, String search, Pageable pageable) {
		requireQikink();
		Pageable page = Paging.sorted(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), "createdAt", "name");
		String orderBy = page.getSort().stream()
			.map(order -> COLUMNS.get(order.getProperty()) + (order.isAscending() ? " asc" : " desc"))
			.collect(Collectors.joining(", ")) + ", c.created_at desc";
		String term = StringUtils.hasText(search) ? search.strip() : null;
		if (term != null && term.length() > SEARCH) {
			term = term.substring(0, SEARCH);
		}
		ProductPage found = links.findProducts(complete, term, orderBy, page.getPageSize(), page.getOffset());
		return new PageImpl<>(found.content().stream().map(FulfilmentSkuServiceImpl::response).toList(), page, found.totalElements());
	}

	@Override
	@Transactional(readOnly = true)
	public List<FulfilmentVariantResponse> variants(Long productId) {
		requireQikink();
		if (!products.existsById(productId)) {
			throw ApiException.notFound("Product not found.");
		}
		return links.findVariants(productId).stream().map(FulfilmentSkuServiceImpl::response).toList();
	}

	@Override
	@Transactional
	public FulfilmentVariantResponse link(Long variantId, FulfilmentSkuRequest request) {
		requireQikink();
		FulfilmentVariantResponse before = variant(variantId);
		links.link(variantId, FulfilmentServiceImpl.PROVIDER,
				new Link(request.qikinkSku().strip(), Boolean.TRUE.equals(request.plain())), clock.instant());
		FulfilmentVariantResponse after = variant(variantId);
		audit.record("FULFILMENT_LINKED", "variant", variantId, (before.qikinkSku() == null) ? null : before, after);
		return after;
	}

	@Override
	@Transactional
	public void unlink(Long variantId) {
		requireQikink();
		FulfilmentVariantResponse before = variant(variantId);
		if (links.unlink(variantId)) {
			audit.record("FULFILMENT_UNLINKED", "variant", variantId, before, null);
		}
	}

	@Override
	@Transactional
	public void importFromSettings() {
		if (!settings.enabled()) {
			return;
		}
		Map<String, String> pairs = settings.skuMap();
		if (pairs.isEmpty() || links.existsAny()) {
			return;
		}
		int copied = 0;
		List<String> unknown = new ArrayList<>();
		for (Map.Entry<String, String> pair : pairs.entrySet()) {
			Optional<ProductVariant> variant = variants.findBySku(pair.getKey());
			if (variant.isEmpty()) {
				unknown.add(pair.getKey());
				continue;
			}
			links.link(variant.get().getId(), FulfilmentServiceImpl.PROVIDER, parse(pair.getValue()), clock.instant());
			copied++;
		}
		log.info("Copied {} Qikink links from QIKINK_SKUS; edit them in the console and remove the line from the env", copied);
		if (!unknown.isEmpty()) {
			log.warn("QIKINK_SKUS names SKUs no variant has, not copied: {}", String.join(", ", unknown));
		}
	}

	/** Matessa has no maker: the endpoints answer as if they were not there. */
	private void requireQikink() {
		if (!settings.enabled()) {
			throw ApiException.notFound("Not found.");
		}
	}

	private FulfilmentVariantResponse variant(Long variantId) {
		return links.findVariant(variantId).map(FulfilmentSkuServiceImpl::response)
			.orElseThrow(() -> ApiException.notFound("Variant not found."));
	}

	private static FulfilmentProductResponse response(ProductRow row) {
		return new FulfilmentProductResponse(row.productId(), row.name(), row.imageUrl(), row.active(), row.variants(), row.linked());
	}

	private static FulfilmentVariantResponse response(VariantRow row) {
		return new FulfilmentVariantResponse(row.variantId(), row.productId(), row.sku(), row.size(), row.color(), row.externalSku(),
				row.plain());
	}

	/** {@code plain:MRnHs-Bk-L} is a catalogue item sent unprinted, as ADR-0020 wrote it. */
	private static Link parse(String mapped) {
		boolean plain = mapped.startsWith(Qikink.Line.PLAIN);
		return new Link(plain ? mapped.substring(Qikink.Line.PLAIN.length()).strip() : mapped, plain);
	}

}
