package com.ecommerce.store.dto.response.analytics;

public record MostWishlistedResponse(Long productVariantId, String sku, long wishlistCount) {
}
