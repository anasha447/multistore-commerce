package com.ecommerce.store.dto.response;

import java.math.BigDecimal;

/** month is YYYY-MM in the shop's time zone. */
public record RevenueTrendPoint(String month, BigDecimal revenue) {
}
