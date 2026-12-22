package com.ecommerce.store.service.interfaces.cart;

import com.ecommerce.store.dto.response.cart.CartLines;

/**
 * An account's cart lines, answered from Redis when it can be (CACHING.md: lines per user). Prices and stock are
 * never cached with them. CartService owns the tables and clears the entry after each change commits.
 */
public interface CartReadService {

	/** Null when the account has no cart yet. */
	CartLines lines(Long userId);

}
