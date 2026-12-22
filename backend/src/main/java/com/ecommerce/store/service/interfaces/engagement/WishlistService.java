package com.ecommerce.store.service.interfaces.engagement;

import com.ecommerce.store.dto.request.engagement.WishlistItemRequest;
import com.ecommerce.store.dto.response.engagement.WishlistItemResponse;
import com.ecommerce.store.dto.response.engagement.WishlistResponse;

/** Owns wishlists. Read from Redis per account; every change clears it after the commit. */
public interface WishlistService {

	WishlistResponse get(Long userId);

	/** Creates the wishlist on first use. 400 unknown variant; 409 already there. */
	WishlistItemResponse add(Long userId, WishlistItemRequest request);

	void remove(Long userId, Long itemId);

}
