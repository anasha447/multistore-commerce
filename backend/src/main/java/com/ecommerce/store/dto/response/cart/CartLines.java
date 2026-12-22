package com.ecommerce.store.dto.response.cart;

import java.util.List;
import com.ecommerce.store.model.cart.CartItem;

/** An account's cart lines as cached in Redis, without prices or stock. Never sent to a browser. */
public record CartLines(Long cartId, List<Line> lines) {

	public record Line(Long id, Long variantId, int quantity) {

		public static Line from(CartItem item) {
			return new Line(item.getId(), item.getVariantId(), item.getQuantity());
		}

	}

}
