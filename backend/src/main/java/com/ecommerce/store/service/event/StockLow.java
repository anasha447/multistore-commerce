package com.ecommerce.store.service.event;

/** A sale left a variant at or below its restock level; stored with the sale. */
public record StockLow(long variantId) {
}
