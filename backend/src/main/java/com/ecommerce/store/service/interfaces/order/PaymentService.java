package com.ecommerce.store.service.interfaces.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.ecommerce.store.config.payment.PaymentProvider;
import com.ecommerce.store.model.enums.PaymentMethod;

/** Owns payment_attempts. Orders ask it how a new order is paid; it never changes an order itself. */
public interface PaymentService {

	/** { "methods": [...] }, as the storefront reads it. */
	Map<String, List<PaymentMethod>> methods();

	/** 400 when this copy does not offer the method. Nothing is written. */
	void checkOffered(PaymentMethod method);

	/** In the order transaction: records the attempt and answers what the order starts as. */
	PaymentProvider.Started start(Long orderId, String orderNumber, PaymentMethod method, BigDecimal amount);

	/** In the order transaction: completed attempts become refunded. */
	void refund(Long orderId);

	/** In the order transaction: the cash arrived, so pending attempts become completed. */
	void complete(Long orderId);

}
