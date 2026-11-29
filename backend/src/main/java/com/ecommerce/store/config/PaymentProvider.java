package com.ecommerce.store.config;

import java.math.BigDecimal;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;

/**
 * How an order is paid: a seam with one adapter per way (ARCHITECTURE). Cash on delivery today; a fake online
 * provider outside production; Razorpay in phase 2, which will call out after the commit, never inside it.
 */
public interface PaymentProvider {

	PaymentMethod method();

	/** The provider's name in payment_attempts. */
	String name();

	/** Inside the order transaction, so no network: what the new order starts as. */
	Started start(String orderNumber, BigDecimal amount);

	/** providerRef is unique per provider; transactionId is what the order shows, null until paid. */
	record Started(OrderStatus orderStatus, PaymentStatus paymentStatus, String providerRef, String transactionId) {
	}

}
