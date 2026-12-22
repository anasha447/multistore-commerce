package com.ecommerce.store.service.event;

/** Stored with the order and delivered after commit. Only the id: the listener reads the rest, and no address is stored. */
public record OrderPlaced(long orderId) {
}
