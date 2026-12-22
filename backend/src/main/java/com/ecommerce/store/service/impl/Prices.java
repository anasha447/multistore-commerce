package com.ecommerce.store.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.ecommerce.store.model.catalog.Product;
import com.ecommerce.store.model.catalog.ProductVariant;
import com.ecommerce.store.repository.catalog.CategoryRepository;
import com.ecommerce.store.repository.promotion.DiscountRepository;
import com.ecommerce.store.service.Pricing;

/** What the catalog shows of a variant's price; the rules themselves are in Pricing. */
final class Prices {

	private Prices() {
	}

	static BigDecimal list(ProductVariant variant, Product product) {
		return (variant.getPriceOverride() != null) ? variant.getPriceOverride() : product.getBasePrice();
	}

	/** The discounts on the product or on any category above it, at that moment. */
	static List<Pricing.Reduction> applying(Product product, DiscountRepository discounts, CategoryRepository categories,
			Instant now) {
		return discounts.findApplying(product.getId(), categories.findPath(product.getCategoryId()), now)
			.stream()
			.map(discount -> new Pricing.Reduction(discount.getType(), discount.getValue()))
			.toList();
	}

}
