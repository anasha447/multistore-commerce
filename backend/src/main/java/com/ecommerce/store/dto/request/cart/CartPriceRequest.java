package com.ecommerce.store.dto.request.cart;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A guest basket kept in the browser. */
public record CartPriceRequest(@NotNull @Size(max = 50) List<@Valid @NotNull CartItemRequest> items) {
}
