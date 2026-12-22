package com.ecommerce.store.config.payment;

import java.math.BigDecimal;
import java.time.Duration;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;

/**
 * How an order is paid: a seam with one adapter per way (ARCHITECTURE). Cash on delivery; UPI to the store's own UPI
 * ID, confirmed by staff (ADR-0021); a fake online provider outside production; Razorpay in phase 2, which will call
 * out after the commit, never inside it.
 */
public interface PaymentProvider {

	PaymentMethod method();

	/** The provider's name in payment_attempts. */
	String name();

	/** Inside the order transaction, so no network: what the new order starts as. */
	Started start(String orderNumber, BigDecimal amount);

	/**
	 * providerRef is unique per provider; transactionId is what the order shows, null until paid. hold is how long an
	 * unpaid order keeps its stock before it is cancelled; null when it waits as long as it takes (cash on delivery).
	 */
	record Started(OrderStatus orderStatus, PaymentStatus paymentStatus, String providerRef, String transactionId, Duration hold) {
	}

}
