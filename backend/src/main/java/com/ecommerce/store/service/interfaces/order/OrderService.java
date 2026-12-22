package com.ecommerce.store.service.interfaces.order;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.order.UpdateOrderStatusRequest;
import com.ecommerce.store.dto.request.order.UpdateShippingRequest;
import com.ecommerce.store.dto.response.order.OrderResponse;
import com.ecommerce.store.dto.response.order.OrderStatusHistoryResponse;
import com.ecommerce.store.dto.response.order.OrderSummaryResponse;
import com.ecommerce.store.service.support.NewOrder;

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

	/**
	 * The owner or staff, before it ships. Puts the stock back, gives the coupon use back and refunds a completed
	 * payment, all in one transaction. 409 when shipped or already cancelled.
	 */
	OrderResponse cancel(Long userId, Long orderId);

	/** Staff: only legal moves (400 otherwise). PAID completes a pending payment; SHIPPED and DELIVERED move shipping. */
	OrderResponse changeStatus(Long orderId, UpdateOrderStatusRequest request);

	/** Staff: how it is sent and its tracking number. */
	OrderResponse changeShipping(Long orderId, UpdateShippingRequest request);

	/** A guest order by its number and the email it was placed with; 404 otherwise, and for account orders. */
	OrderResponse track(String orderNumber, String email);

	/** Cancels a guest order found as {@link #track} finds it, with the same rules as an account's cancel. */
	OrderResponse cancelTracked(String orderNumber, String email);

	/** Unpaid orders whose hold has passed (ADR-0021), at most max, the longest overdue first. */
	List<Long> pastHold(int max);

	/**
	 * Cancels an order still unpaid after its hold, through the normal cancel: stock and coupon go back. False when it
	 * was paid or cancelled meanwhile, or its hold has not passed: then nothing changes.
	 */
	boolean letGo(Long orderId);

	/** For checkout's own replay of a key: no owner check here; callers check who asks. */
	OrderResponse load(Long orderId);

}
