package com.ecommerce.store.dto.response.analytics;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** BUSINESS-RULES section 6. Money counts orders with payment COMPLETED. */
public record SalesAnalyticsResponse(Revenue revenue, long totalOrders, Map<String, Long> ordersByStatus,
		BigDecimal averageOrderValue, BigDecimal totalDiscountsGiven, long couponRedemptions, Refunds refunds,
		List<PaymentMethodRevenue> revenueByPaymentMethod, Operations operations) {

	/** monthOverMonthPct is null when last month had no revenue. */
	public record Revenue(BigDecimal today, BigDecimal thisWeek, BigDecimal thisMonth, BigDecimal thisYear, BigDecimal allTime,
			Double monthOverMonthPct) {
	}

	public record Refunds(long count, BigDecimal amount) {
	}

	public record PaymentMethodRevenue(String paymentMethod, long orders, BigDecimal revenue) {
	}

	/** avgHoursToShip is null when no order has shipped. */
	public record Operations(long awaitingPayment, long awaitingShipment, Double avgHoursToShip) {
	}

}
