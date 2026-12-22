package com.ecommerce.store.service.event;

/** Stored with the cancellation, whoever cancelled. */
public record OrderCancelled(long orderId) {
}
