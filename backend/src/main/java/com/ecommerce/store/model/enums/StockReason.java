package com.ecommerce.store.model.enums;

/** Why a stock level changed. */
public enum StockReason {

	/** Staff set the level, or a variant was created with stock. */
	ADJUSTMENT,

	/** An order took it. */
	SALE,

	/** A cancelled order put it back. */
	RETURN

}
