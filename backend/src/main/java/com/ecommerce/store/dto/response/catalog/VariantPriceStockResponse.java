package com.ecommerce.store.dto.response.catalog;

import java.math.BigDecimal;

/** available: product and variant are active. It does not depend on stock. */
public record VariantPriceStockResponse(Long variantId, Long productId, String sku, String productName,
		BigDecimal effectivePrice, int stockQuantity, boolean available) {

	/** The same answer with today's stock: the catalog part is cached apart from the stock. */
	public VariantPriceStockResponse withStock(int stock) {
		return new VariantPriceStockResponse(variantId, productId, sku, productName, effectivePrice, stock, available);
	}

}
