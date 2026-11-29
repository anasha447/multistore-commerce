package com.ecommerce.store.dto.response;

public record MostWishlistedResponse(Long productVariantId, String sku, long wishlistCount) {
}
