package com.ecommerce.store.dto.request.engagement;

import jakarta.validation.constraints.NotNull;

public record WishlistItemRequest(@NotNull Long productVariantId) {
}
