package com.ecommerce.store.service.event;

import com.ecommerce.store.model.enums.OrderStatus;

/** A move other than cancelling, stored with the move. */
public record OrderStatusChanged(long orderId, OrderStatus status) {
}
