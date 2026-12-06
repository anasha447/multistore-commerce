package com.ecommerce.store.model.enums;

/** Where an order stands with the outside maker (ADR-0020). */
public enum FulfilmentStatus {

	/** Claimed: the call is being made. */
	SENDING,
	/** Accepted by the maker; followed until it is delivered. */
	SENT,
	/** The call failed on the way (network, 5xx, rate limit); the event is delivered again. */
	FAILED,
	/** Needs staff: refused, a mixed order, cancelled here, or a problem the maker reported. */
	HELD,
	/** Delivered. */
	DONE

}
