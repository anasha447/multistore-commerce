package com.ecommerce.store.service.impl.cart;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.response.cart.CartLines;
import com.ecommerce.store.repository.cart.CartItemRepository;
import com.ecommerce.store.repository.cart.CartRepository;
import com.ecommerce.store.service.interfaces.cart.CartReadService;

/** Reads only. The key is the account from the verified token, so one account never sees another's lines. */
@Service
@RequiredArgsConstructor
class CartReadServiceImpl implements CartReadService {

	private final CartRepository carts;

	private final CartItemRepository items;

	@Override
	@Cacheable(cacheNames = CacheNames.CART, key = "#userId", sync = true)
	@Transactional(readOnly = true)
	public CartLines lines(Long userId) {
		return carts.findIdByUserId(userId)
			.map(cartId -> new CartLines(cartId, items.findLines(cartId).stream().map(CartLines.Line::from).toList()))
			.orElse(null);
	}

}
