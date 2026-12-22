package com.ecommerce.store.dto.response.cart;

import java.math.BigDecimal;

/** lineTotal is null when the line cannot be sold; name, SKU and price are null for a variant that does not exist. */
public record CartLineResponse(Long id, Long productVariantId, String productName, String sku, BigDecimal unitPrice,
		int quantity, BigDecimal lineTotal, boolean available, int stockQuantity) {
}
