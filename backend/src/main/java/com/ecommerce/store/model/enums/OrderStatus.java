package com.ecommerce.store.model.enums;

/** The order's state machine (CHECKOUT-AND-ORDERS section 3). */
public enum OrderStatus {

	PENDING, PAID, SHIPPED, DELIVERED, CANCELLED;

	/** Only these moves are legal; everything else, including staying, is not. */
	public boolean canMoveTo(OrderStatus next) {
		return switch (this) {
			case PENDING -> next == PAID || next == CANCELLED;
			case PAID -> next == SHIPPED || next == CANCELLED;
			case SHIPPED -> next == DELIVERED;
			case DELIVERED, CANCELLED -> false;
		};
	}

}
