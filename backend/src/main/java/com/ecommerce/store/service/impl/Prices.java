package com.ecommerce.store.service.impl;

import java.math.BigDecimal;
import com.ecommerce.store.model.Product;
import com.ecommerce.store.model.ProductVariant;

/** The list price and, until discounts arrive in Sprint 5, the effective price of a variant. */
final class Prices {

	private Prices() {
	}

	static BigDecimal list(ProductVariant variant, Product product) {
		return (variant.getPriceOverride() != null) ? variant.getPriceOverride() : product.getBasePrice();
	}

	static BigDecimal effective(BigDecimal listPrice) {
		return listPrice;
	}

}
