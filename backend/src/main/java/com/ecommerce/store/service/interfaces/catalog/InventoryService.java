package com.ecommerce.store.service.interfaces.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Stock, and the only way to change it. Every change writes a movement in the same transaction, so the
 * sum of movements always equals the level. Changes run inside the caller's transaction.
 */
public interface InventoryService {

	/** Current levels from Postgres; a variant without a level is missing from the answer. Checkout reads these. */
	Map<Long, Integer> levels(Collection<Long> variantIds);

	/** One level for display, cached for 30 s and cleared after every change; null when there is none. */
	Integer level(Long variantId);

	/**
	 * Takes the quantities for a sale, all or nothing. Answers 409 when one is short. Repeating the same
	 * reference changes nothing, so a retried checkout cannot take twice.
	 */
	void take(String reference, Map<Long, Integer> quantities);

	/** Puts back what a sale took; repeating the same reference changes nothing. */
	void putBack(String reference, Map<Long, Integer> quantities);

	/**
	 * The invariant (CHECKOUT-AND-ORDERS section 4): every level equals the sum of its movements. Answers the
	 * variants where it does not, and logs each; runs every night where jobs are on.
	 */
	List<Long> checkLedger();

	/** Sets a level from a staff edit or a new variant; writes a movement only when it changes. */
	void setLevel(Long variantId, int quantity);

}
