package com.ecommerce.store.service.interfaces.fulfilment;

import com.ecommerce.store.service.event.OrderCancelled;
import com.ecommerce.store.service.event.OrderPlaced;
import com.ecommerce.store.service.event.OrderStatusChanged;

/**
 * Hands orders of Qikink's pieces to Qikink and follows them to the door (ADR-0020). Exists only in the adventure
 * store with QIKINK_ENABLED on. Listeners run after commit on their own thread, outside any transaction.
 */
public interface FulfilmentService {

	/** An order paid online at checkout goes at once. */
	void orderPlaced(OrderPlaced event);

	/** PAID ("Mark dispatched" for cash on delivery) sends the order. */
	void orderStatusChanged(OrderStatusChanged event);

	/** Qikink cannot be told: an order already there is held for staff to cancel in the Qikink dashboard. */
	void orderCancelled(OrderCancelled event);

	/** Asks Qikink about every sent order and moves ours along: SHIPPED with the AWB, then DELIVERED. */
	void followUp();

}
