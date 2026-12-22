package com.ecommerce.store.service.support;

import java.math.BigDecimal;
import java.util.List;
import com.ecommerce.store.model.enums.PaymentMethod;

/** What checkout hands to OrderService: a priced basket and how it is paid and sent. Exactly one of userId and guestEmail. */
public record NewOrder(String orderNumber, Long userId, String guestEmail, List<Pricing.QuotedLine> lines, BigDecimal subtotal,
		BigDecimal discountAmount, BigDecimal total, String couponCode, String shippingAddress, String shippingState,
		PaymentMethod paymentMethod, String shippingMethod) {
}
