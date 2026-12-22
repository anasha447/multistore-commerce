package com.ecommerce.store.dto.response.cart;

import java.math.BigDecimal;
import java.util.List;

/** cartId and userId are null for a guest basket priced by POST /api/cart/price. */
public record CartResponse(Long cartId, Long userId, List<CartLineResponse> items, BigDecimal subtotal) {
}
