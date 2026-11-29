package com.ecommerce.store.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.ecommerce.store.model.Order;
import com.ecommerce.store.model.OrderItem;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.enums.ShippingStatus;

/** shippingAddress is a string holding JSON: the storefront parses it. */
public record OrderResponse(Long id, String orderNumber, Long userId, OrderStatus status, BigDecimal subtotal,
		BigDecimal discountAmount, BigDecimal total, String couponCode, String shippingAddress, PaymentStatus paymentStatus,
		PaymentMethod paymentMethod, String transactionId, ShippingStatus shippingStatus, String shippingMethod,
		String trackingNumber, List<OrderItemResponse> items, Instant createdAt) {

	public static OrderResponse from(Order order, List<OrderItem> items) {
		return new OrderResponse(order.getId(), order.getOrderNumber(), order.getUserId(), order.getStatus(), order.getSubtotal(),
				order.getDiscountAmount(), order.getTotal(), order.getCouponCode(), order.getShippingAddress(),
				order.getPaymentStatus(), order.getPaymentMethod(), order.getTransactionId(), order.getShippingStatus(),
				order.getShippingMethod(), order.getTrackingNumber(), items.stream().map(OrderItemResponse::from).toList(),
				order.getCreatedAt());
	}

}
