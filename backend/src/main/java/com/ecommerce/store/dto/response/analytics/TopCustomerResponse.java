package com.ecommerce.store.dto.response.analytics;

import java.math.BigDecimal;

public record TopCustomerResponse(Long userId, long orders, BigDecimal totalSpent) {
}
