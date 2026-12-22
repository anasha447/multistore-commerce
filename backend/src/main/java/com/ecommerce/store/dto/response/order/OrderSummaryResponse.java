package com.ecommerce.store.dto.response.order;

import java.math.BigDecimal;
import java.time.Instant;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.enums.ShippingStatus;
import com.ecommerce.store.model.order.Order;

/** An order in a list: no lines, so a page is one query. */
public record OrderSummaryResponse(Long id, String orderNumber, Long userId, OrderStatus status, BigDecimal total,
		PaymentStatus paymentStatus, ShippingStatus shippingStatus, Instant createdAt) {

	public static OrderSummaryResponse from(Order order) {
		return new OrderSummaryResponse(order.getId(), order.getOrderNumber(), order.getUserId(), order.getStatus(), order.getTotal(),
				order.getPaymentStatus(), order.getShippingStatus(), order.getCreatedAt());
	}

}
