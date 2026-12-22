package com.ecommerce.store.service.impl.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import com.ecommerce.store.config.cache.ClearsCatalog;
import com.ecommerce.store.dto.request.catalog.ProductVariantRequest;
import com.ecommerce.store.dto.response.catalog.ProductVariantResponse;
import com.ecommerce.store.dto.response.catalog.VariantPriceStockResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.catalog.Product;
import com.ecommerce.store.model.catalog.ProductVariant;
import com.ecommerce.store.repository.catalog.CategoryRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.repository.promotion.DiscountRepository;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.catalog.CatalogReadService;
import com.ecommerce.store.service.interfaces.catalog.InventoryService;
import com.ecommerce.store.service.interfaces.catalog.VariantService;
import com.ecommerce.store.service.support.Prices;
import com.ecommerce.store.service.support.Pricing;
import com.ecommerce.store.service.support.Skus;

/** Reads products directly; changes them never. Stock goes through InventoryService. */
@Service
@RequiredArgsConstructor
class VariantServiceImpl implements VariantService {

	private final ProductVariantRepository variants;

	private final ProductRepository products;

	private final InventoryService inventory;

	private final CatalogReadService reads;

	private final AuditService audit;

	private final DiscountRepository discounts;

	private final CategoryRepository categories;

	private final Clock clock;

	/** The catalog part from one cache, each variant's stock from another (30 s). */
	@Override
	public List<ProductVariantResponse> forProduct(Long productId) {
		List<ProductVariantResponse> catalog = reads.variants(productId);
		if (catalog == null) {
			throw ApiException.notFound("Product not found.");
		}
		return catalog.stream().map(variant -> variant.withStock(stock(variant.id()))).toList();
	}

	@Override
	public VariantPriceStockResponse priceAndStock(Long variantId) {
		VariantPriceStockResponse catalog = reads.variant(variantId);
		if (catalog == null) {
			throw ApiException.notFound("Variant not found.");
		}
		return catalog.withStock(stock(variantId));
	}

	@Override
	@ClearsCatalog
	@Transactional
	public ProductVariantResponse create(Long productId, ProductVariantRequest request) {
		Product product = product(productId);
		variants.lockProduct(productId);
		variants.findByProductIdAndDefaultVariantTrue(productId).filter(ProductVariant::isActive).ifPresent(defaultVariant -> {
			ProductVariantResponse before = response(defaultVariant, product, stockOf(defaultVariant));
			defaultVariant.setActive(false);
			audit.record("VARIANT_DELETED", "variant", defaultVariant.getId(), before,
					response(defaultVariant, product, stockOf(defaultVariant)));
		});
		ProductVariant variant = new ProductVariant();
		variant.setProductId(productId);
		variant.setSku(freeSku(Skus.start(product.getName(), request.color(), request.size())));
		apply(variant, request);
		ProductVariant saved = variants.saveAndFlush(variant);
		inventory.setLevel(saved.getId(), request.stockQuantity());
		ProductVariantResponse after = response(saved, product, request.stockQuantity());
		audit.record("VARIANT_CREATED", "variant", saved.getId(), null, after);
		return after;
	}

	@Override
	@ClearsCatalog
	@Transactional
	public ProductVariantResponse update(Long id, ProductVariantRequest request) {
		ProductVariant variant = find(id);
		Product product = product(variant.getProductId());
		ProductVariantResponse before = response(variant, product, stockOf(variant));
		apply(variant, request);
		variants.saveAndFlush(variant);
		inventory.setLevel(id, request.stockQuantity());
		ProductVariantResponse after = response(variant, product, request.stockQuantity());
		audit.record("VARIANT_UPDATED", "variant", id, before, after);
		return after;
	}

	@Override
	@ClearsCatalog
	@Transactional
	public void delete(Long id) {
		ProductVariant variant = find(id);
		if (variant.isDefaultVariant()) {
			throw ApiException.badRequest("This is the product's own stock; set it to 0 instead, or delete the product.");
		}
		Product product = product(variant.getProductId());
		variants.lockProduct(product.getId());
		ProductVariantResponse before = response(variant, product, stockOf(variant));
		variant.setActive(false);
		variants.saveAndFlush(variant);
		audit.record("VARIANT_DELETED", "variant", id, before, response(variant, product, stockOf(variant)));
		if (!variants.existsByProductIdAndDefaultVariantFalseAndActiveTrue(product.getId())) {
			bringBackDefault(product);
		}
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void createDefault(Product product, int stock) {
		ProductVariant variant = new ProductVariant();
		variant.setProductId(product.getId());
		variant.setDefaultVariant(true);
		variant.setSku(freeSku(Skus.start(product.getName(), null, null)));
		ProductVariant saved = variants.saveAndFlush(variant);
		inventory.setLevel(saved.getId(), stock);
	}

	/** With stock 0: what it once held was sold or moved to the real variants. */
	private void bringBackDefault(Product product) {
		ProductVariant defaultVariant = variants.findByProductIdAndDefaultVariantTrue(product.getId()).orElse(null);
		if (defaultVariant == null) {
			createDefault(product, 0);
			return;
		}
		defaultVariant.setActive(true);
		variants.saveAndFlush(defaultVariant);
		inventory.setLevel(defaultVariant.getId(), 0);
		audit.record("VARIANT_UPDATED", "variant", defaultVariant.getId(), null, response(defaultVariant, product, 0));
	}

	/** The default variant keeps no size, colour or description: while it is the product's only form, the product's own
	 *  description is the one shown (ADR-0022). A blank description is none. */
	private static void apply(ProductVariant variant, ProductVariantRequest request) {
		variant.setSize(variant.isDefaultVariant() ? null : request.size());
		variant.setColor(variant.isDefaultVariant() ? null : request.color());
		variant.setDescription((variant.isDefaultVariant() || !StringUtils.hasText(request.description())) ? null
				: request.description().strip());
		variant.setPriceOverride((request.priceOverride() == null) ? null : request.priceOverride().setScale(2, RoundingMode.HALF_UP));
		variant.setRestockLevel(request.restockLevel());
		variant.setActive(true);
	}

	private String freeSku(String start) {
		variants.lockSkuStart(start);
		int number = 1;
		while (variants.existsBySku(Skus.numbered(start, number))) {
			number++;
		}
		return Skus.numbered(start, number);
	}

	private ProductVariantResponse response(ProductVariant variant, Product product, int stock) {
		BigDecimal list = Prices.list(variant, product);
		return ProductVariantResponse.from(variant, list,
				Pricing.effective(list, Prices.applying(product, discounts, categories, clock.instant())), stock);
	}

	/** Live from Postgres: what a write compares and records must not come from a cache. */
	private int stockOf(ProductVariant variant) {
		return inventory.levels(List.of(variant.getId())).getOrDefault(variant.getId(), 0);
	}

	private int stock(Long variantId) {
		Integer level = inventory.level(variantId);
		return (level == null) ? 0 : level;
	}

	private ProductVariant find(Long id) {
		return variants.findById(id).orElseThrow(() -> ApiException.notFound("Variant not found."));
	}

	private Product product(Long id) {
		return products.findById(id).orElseThrow(() -> ApiException.notFound("Product not found."));
	}

}
