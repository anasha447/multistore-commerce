package com.ecommerce.store.dto.response.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.enums.ShippingStatus;
import com.ecommerce.store.model.order.Order;
import com.ecommerce.store.model.order.OrderItem;

/** shippingAddress is a string holding JSON: the storefront parses it. */
/** {@code customerName} and {@code customerEmail}: the account's, or a guest's recipient name and order email (added 30 Nov 2026). */
public record OrderResponse(Long id, String orderNumber, Long userId, String customerName, String customerEmail,
		OrderStatus status, BigDecimal subtotal,
		BigDecimal discountAmount, BigDecimal total, String couponCode, String shippingAddress, PaymentStatus paymentStatus,
		PaymentMethod paymentMethod, String transactionId, ShippingStatus shippingStatus, String shippingMethod,
		String trackingNumber, List<OrderItemResponse> items, Instant createdAt) {

	public static OrderResponse from(Order order, List<OrderItem> items, String customerName, String customerEmail) {
		return new OrderResponse(order.getId(), order.getOrderNumber(), order.getUserId(), customerName, customerEmail,
				order.getStatus(), order.getSubtotal(),
				order.getDiscountAmount(), order.getTotal(), order.getCouponCode(), order.getShippingAddress(),
				order.getPaymentStatus(), order.getPaymentMethod(), order.getTransactionId(), order.getShippingStatus(),
				order.getShippingMethod(), order.getTrackingNumber(), items.stream().map(OrderItemResponse::from).toList(),
				order.getCreatedAt());
	}

	/** For somebody who gave a number and an email but did not sign in: without the address, the phone in it, or the account. */
	public OrderResponse forTracking() {
		return new OrderResponse(id, orderNumber, null, customerName, customerEmail, status, subtotal, discountAmount, total,
				couponCode, null, paymentStatus, paymentMethod, null, shippingStatus, shippingMethod, trackingNumber, items,
				createdAt);
	}

}
