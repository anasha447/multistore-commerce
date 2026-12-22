package com.ecommerce.store.service.interfaces.order;

import com.ecommerce.store.dto.request.order.CheckoutRequest;
import com.ecommerce.store.dto.request.order.GuestCheckoutRequest;
import com.ecommerce.store.dto.response.order.OrderResponse;

/**
 * A basket becomes an order in one transaction, with no network call inside it (CHECKOUT-AND-ORDERS section 2).
 * Locks are taken in one order everywhere: idempotency key, variants by ascending id, coupon, order. Owns the
 * idempotency keys.
 */
public interface CheckoutService {

	/**
	 * The signed-in customer's cart. 400 when it is empty; 409 out of stock, unavailable, coupon not applicable.
	 * With a key: the same key and request give the same order (also once the cart is empty), another request
	 * 422 IDEMPOTENCY_KEY_REUSED, while the first still runs or when its commit result is unknown 409
	 * REQUEST_IN_PROGRESS.
	 *
	 * @param key the Idempotency-Key header, or null
	 */
	OrderResponse checkout(Long userId, CheckoutRequest request, String key);

	/** A guest's basket; the same rules, with coupon limits and keys counted by the lower-cased email. */
	OrderResponse guestCheckout(GuestCheckoutRequest request, String key);

	/** Keys older than a day are removed. */
	int forgetOldKeys();

}
