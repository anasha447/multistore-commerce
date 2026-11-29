package com.ecommerce.store.service.interfaces;

import com.ecommerce.store.dto.response.OrderResponse;
import com.ecommerce.store.service.NewOrder;

/** Owns orders, their lines and their history. */
public interface OrderService {

	/** A number no order has yet (CHECKOUT-AND-ORDERS section 6). */
	String newNumber();

	/**
	 * In the checkout transaction: writes the order, its lines and its first history row, and starts the payment,
	 * which decides the first status. Every line must be available.
	 */
	OrderResponse place(NewOrder order);

	/** A guest order by its number and the email it was placed with; 404 otherwise, and for account orders. */
	OrderResponse track(String orderNumber, String email);

	/** For checkout's own replay of a key: no owner check here; callers check who asks. */
	OrderResponse load(Long orderId);

}
