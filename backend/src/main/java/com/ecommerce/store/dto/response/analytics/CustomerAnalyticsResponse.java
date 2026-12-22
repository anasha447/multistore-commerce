package com.ecommerce.store.dto.response.analytics;

import java.util.Map;

public record CustomerAnalyticsResponse(long totalUsers, long totalCustomers, long newThisMonth, long newThisYear,
		Map<String, Long> usersByRole) {
}
