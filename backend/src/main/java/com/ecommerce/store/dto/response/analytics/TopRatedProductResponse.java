package com.ecommerce.store.dto.response.analytics;

public record TopRatedProductResponse(Long productId, String productName, double averageRating, long reviewCount) {
}
