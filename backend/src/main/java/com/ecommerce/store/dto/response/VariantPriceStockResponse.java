package com.ecommerce.store.dto.response;

import java.math.BigDecimal;

/** available: product and variant are active. It does not depend on stock. */
public record VariantPriceStockResponse(Long variantId, Long productId, String sku, String productName,
		BigDecimal effectivePrice, int stockQuantity, boolean available) {
}
