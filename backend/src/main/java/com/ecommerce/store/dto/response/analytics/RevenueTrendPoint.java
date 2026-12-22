package com.ecommerce.store.dto.response.analytics;

import java.math.BigDecimal;

/** month is YYYY-MM in the shop's time zone. */
public record RevenueTrendPoint(String month, BigDecimal revenue) {
}
