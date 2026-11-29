package com.ecommerce.store.service.interfaces;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.response.OrderResponse;
import com.ecommerce.store.dto.response.OrderStatusHistoryResponse;
import com.ecommerce.store.dto.response.OrderSummaryResponse;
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

	/** The orders of the account, newest first unless sorted otherwise. */
	Page<OrderSummaryResponse> mine(Long userId, Pageable pageable);

	/** Every order, for staff. */
	Page<OrderSummaryResponse> all(Pageable pageable);

	/** The owner or staff; anyone else gets 404, as if it did not exist. */
	OrderResponse get(Long userId, Long orderId);

	OrderResponse byNumber(Long userId, String orderNumber);

	List<OrderStatusHistoryResponse> history(Long userId, Long orderId);

	/** A guest order by its number and the email it was placed with; 404 otherwise, and for account orders. */
	OrderResponse track(String orderNumber, String email);

	/** For checkout's own replay of a key: no owner check here; callers check who asks. */
	OrderResponse load(Long orderId);

}
