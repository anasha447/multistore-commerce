package com.ecommerce.store.dto.response.engagement;

import java.util.List;

/** Newest first. */
public record WishlistResponse(Long userId, List<WishlistItemResponse> items) {
}
