package com.ecommerce.store.dto.response;

import java.time.Instant;
import com.ecommerce.store.model.WishlistItem;

public record WishlistItemResponse(Long id, Long productVariantId, Instant addedAt) {

	public static WishlistItemResponse from(WishlistItem item) {
		return new WishlistItemResponse(item.getId(), item.getVariantId(), item.getAddedAt());
	}

}
