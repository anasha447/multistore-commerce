package com.ecommerce.store.dto.response;

/** The average has two decimals and is 0 when there are no reviews. */
public record ReviewSummaryResponse(Long productId, double averageRating, long reviewCount) {
}
