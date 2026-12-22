package com.ecommerce.store.dto.request.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.ecommerce.store.model.enums.OrderStatus;

/** The note goes into the order history. */
public record UpdateOrderStatusRequest(@NotNull OrderStatus status, @Size(max = 500) String note) {
}
