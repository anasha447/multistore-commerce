package com.ecommerce.store.dto.response.fulfilment;

/** One variant and the maker's SKU for it; {@code qikinkSku} null when we ship it ourselves (ADR-0024). */
public record FulfilmentVariantResponse(Long variantId, Long productId, String sku, String size, String color, String qikinkSku,
		boolean plain) {
}
