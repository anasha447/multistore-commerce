package com.ecommerce.store.service.interfaces;

/** Which variants Qikink makes, edited in the adventure console (ADR-0024). Nothing of it where Qikink is off. */
public interface FulfilmentSkuService {

	/**
	 * Copies the links still written in {@code QIKINK_SKUS} into the table, once: only while the table is empty, so a
	 * link removed in the console stays removed. Pairs whose SKU no variant has are logged and skipped.
	 */
	void importFromSettings();

}
