package com.ecommerce.store.service.impl.promotion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.cache.ClearsCatalog;
import com.ecommerce.store.dto.request.promotion.DiscountRequest;
import com.ecommerce.store.dto.response.promotion.DiscountResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.enums.DiscountType;
import com.ecommerce.store.model.promotion.Discount;
import com.ecommerce.store.repository.catalog.CategoryRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.promotion.DiscountRepository;
import com.ecommerce.store.security.request.Caller;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.catalog.CatalogReadService;
import com.ecommerce.store.service.interfaces.promotion.DiscountService;

@Service
@RequiredArgsConstructor
class DiscountServiceImpl implements DiscountService {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private final DiscountRepository discounts;

	private final ProductRepository products;

	private final CategoryRepository categories;

	private final CatalogReadService reads;

	private final AuditService audit;

	private final Caller caller;

	@Override
	public List<DiscountResponse> forProduct(Long productId) {
		return Optional.ofNullable(reads.discountsFor(productId))
			.orElseThrow(() -> ApiException.notFound("Product not found."));
	}

	@Override
	public DiscountResponse get(Long id) {
		return Optional.ofNullable(reads.discount(id)).orElseThrow(DiscountServiceImpl::notFound);
	}

	@Override
	@ClearsCatalog
	@Transactional
	public DiscountResponse create(DiscountRequest request) {
		check(request);
		Discount discount = new Discount();
		discount.setCreatedBy(caller.id().orElse(null));
		return save(discount, null, request, "DISCOUNT_CREATED");
	}

	@Override
	@ClearsCatalog
	@Transactional
	public DiscountResponse update(Long id, DiscountRequest request) {
		Discount discount = find(id);
		check(request);
		return save(discount, DiscountResponse.from(discount), request, "DISCOUNT_UPDATED");
	}

	@Override
	@ClearsCatalog
	@Transactional
	public void delete(Long id) {
		Discount discount = find(id);
		discounts.delete(discount);
		audit.record("DISCOUNT_DELETED", "discount", id, DiscountResponse.from(discount), null);
	}

	/** The creator stays the one who created it. */
	private DiscountResponse save(Discount discount, DiscountResponse before, DiscountRequest request, String action) {
		discount.setProductId(request.productId());
		discount.setCategoryId(request.categoryId());
		discount.setType(request.type());
		discount.setValue(request.value().setScale(2, RoundingMode.HALF_UP));
		discount.setValidFrom(request.validFrom());
		discount.setValidTo(request.validTo());
		discount.setActive(request.active() == null || request.active());
		Discount saved = discounts.saveAndFlush(discount);
		DiscountResponse after = DiscountResponse.from(saved);
		audit.record(action, "discount", saved.getId(), before, after);
		return after;
	}

	/** BUSINESS-RULES section 3, in this order. */
	private void check(DiscountRequest request) {
		if ((request.productId() == null) == (request.categoryId() == null)) {
			throw ApiException.badRequest("Set exactly one of productId or categoryId");
		}
		if (!request.validTo().isAfter(request.validFrom())) {
			throw ApiException.badRequest("validTo must be after validFrom");
		}
		if (request.type() == DiscountType.PERCENTAGE && request.value().compareTo(HUNDRED) > 0) {
			throw ApiException.badRequest("A percentage discount cannot exceed 100");
		}
		if (request.productId() != null && !products.existsById(request.productId())) {
			throw ApiException.badRequest("Product not found: " + request.productId());
		}
		if (request.categoryId() != null && !categories.existsById(request.categoryId())) {
			throw ApiException.badRequest("Category not found: " + request.categoryId());
		}
	}

	private Discount find(Long id) {
		return discounts.findById(id).orElseThrow(DiscountServiceImpl::notFound);
	}

	private static ApiException notFound() {
		return ApiException.notFound("Discount not found.");
	}

}
