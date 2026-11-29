package com.ecommerce.store.service.interfaces;

import com.ecommerce.store.dto.request.CheckoutRequest;
import com.ecommerce.store.dto.response.OrderResponse;

/**
 * A basket becomes an order in one transaction, with no network call inside it (CHECKOUT-AND-ORDERS section 2).
 * Locks are taken in one order everywhere: idempotency key, variants by ascending id, coupon, order.
 */
public interface CheckoutService {

	/** The signed-in customer's cart. 400 when it is empty; 409 out of stock, unavailable, coupon not applicable. */
	OrderResponse checkout(Long userId, CheckoutRequest request);

}
