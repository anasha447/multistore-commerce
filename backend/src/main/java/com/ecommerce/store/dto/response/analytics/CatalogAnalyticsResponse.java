package com.ecommerce.store.dto.response.analytics;

import java.math.BigDecimal;

public record CatalogAnalyticsResponse(Counts counts, Inventory inventory, long totalReviews, Promotions promotions) {

	public record Counts(long products, long variants, long categories) {
	}

	public record Inventory(BigDecimal totalValue, long lowStock, long outOfStock) {
	}

	public record Promotions(long activeCoupons, long activeDiscounts) {
	}

}
