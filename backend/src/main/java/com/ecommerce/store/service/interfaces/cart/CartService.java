package com.ecommerce.store.service.interfaces.cart;

import java.util.List;
import com.ecommerce.store.dto.request.cart.CartItemRequest;
import com.ecommerce.store.dto.request.cart.CartPriceRequest;
import com.ecommerce.store.dto.request.cart.UpdateCartItemRequest;
import com.ecommerce.store.dto.response.cart.CartResponse;
import com.ecommerce.store.service.support.Pricing;

/** Owns carts and their lines. Prices come from Pricing, stock from InventoryService. */
public interface CartService {

	/** Creates an empty cart when the account has none. */
	CartResponse get(Long userId);

	/** More of a variant already in the cart adds up, never above 20 units a line. */
	CartResponse add(Long userId, CartItemRequest request);

	CartResponse update(Long userId, Long itemId, UpdateCartItemRequest request);

	void remove(Long userId, Long itemId);

	void clear(Long userId);

	/** For checkout: the lines from Postgres, never from Redis, in the order added. Empty when there are none. */
	List<Pricing.Line> checkoutLines(Long userId);

	/** A guest basket, priced like a cart: cartId and userId null, a line's id is its variant id. */
	CartResponse price(CartPriceRequest request);

}
