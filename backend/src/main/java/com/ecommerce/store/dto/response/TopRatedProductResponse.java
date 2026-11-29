package com.ecommerce.store.dto.response;

public record TopRatedProductResponse(Long productId, String productName, double averageRating, long reviewCount) {
}
