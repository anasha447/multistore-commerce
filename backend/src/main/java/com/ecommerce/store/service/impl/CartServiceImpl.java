package com.ecommerce.store.service.impl;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.dto.request.CartItemRequest;
import com.ecommerce.store.dto.request.UpdateCartItemRequest;
import com.ecommerce.store.dto.response.CartLineResponse;
import com.ecommerce.store.dto.response.CartResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.CartItem;
import com.ecommerce.store.model.Product;
import com.ecommerce.store.model.ProductVariant;
import com.ecommerce.store.repository.CartItemRepository;
import com.ecommerce.store.repository.CartRepository;
import com.ecommerce.store.repository.ProductRepository;
import com.ecommerce.store.repository.ProductVariantRepository;
import com.ecommerce.store.service.Pricing;
import com.ecommerce.store.service.interfaces.CartService;
import com.ecommerce.store.service.interfaces.InventoryService;
import com.ecommerce.store.service.interfaces.PricingService;

@Service
@RequiredArgsConstructor
class CartServiceImpl implements CartService {

	private final CartRepository carts;

	private final CartItemRepository items;

	private final ProductVariantRepository variants;

	private final ProductRepository products;

	private final PricingService pricing;

	private final InventoryService inventory;

	private final Clock clock;

	@Override
	@Transactional
	public CartResponse get(Long userId) {
		return answer(userId, cartOf(userId));
	}

	@Override
	@Transactional
	public CartResponse add(Long userId, CartItemRequest request) {
		Long variantId = request.productVariantId();
		if (!sellable(variantId)) {
			throw ApiException.badRequest("Variant is not available: " + variantId);
		}
		Long cartId = cartOf(userId);
		items.add(BaseEntity.newId(), cartId, variantId, request.quantity(), Pricing.MAX_UNITS, clock.instant());
		carts.touch(cartId, clock.instant());
		return answer(userId, cartId);
	}

	@Override
	@Transactional
	public CartResponse update(Long userId, Long itemId, UpdateCartItemRequest request) {
		CartItem item = owned(userId, itemId);
		item.setQuantity(request.quantity());
		items.flush();
		carts.touch(item.getCartId(), clock.instant());
		return answer(userId, item.getCartId());
	}

	@Override
	@Transactional
	public void remove(Long userId, Long itemId) {
		CartItem item = owned(userId, itemId);
		items.delete(item);
		carts.touch(item.getCartId(), clock.instant());
	}

	@Override
	@Transactional
	public void clear(Long userId) {
		carts.findIdByUserId(userId).ifPresent(items::deleteLines);
	}

	private Long cartOf(Long userId) {
		return carts.findIdByUserId(userId).orElseGet(() -> {
			carts.addIfMissing(BaseEntity.newId(), userId, clock.instant());
			return carts.findIdByUserId(userId).orElseThrow();
		});
	}

	private boolean sellable(Long variantId) {
		ProductVariant variant = variants.findById(variantId).orElse(null);
		return variant != null && variant.isActive()
				&& products.findById(variant.getProductId()).map(Product::isActive).orElse(false);
	}

	/** Someone else's line answers as missing. */
	private CartItem owned(Long userId, Long itemId) {
		return items.findOwned(itemId, userId).orElseThrow(() -> ApiException.notFound("Cart item not found: " + itemId));
	}

	/** Fresh prices and stock for the lines, in the order they were added. */
	private CartResponse answer(Long userId, Long cartId) {
		List<CartItem> lines = items.findLines(cartId);
		Pricing.Quote quote = pricing.quote(lines.stream().map(line -> new Pricing.Line(line.getVariantId(), line.getQuantity())).toList());
		Map<Long, Pricing.QuotedLine> byVariant = new HashMap<>();
		quote.lines().forEach(line -> byVariant.put(line.variantId(), line));
		Map<Long, Integer> stock = byVariant.isEmpty() ? Map.of() : inventory.levels(byVariant.keySet());
		List<CartLineResponse> answered = lines.stream().map(line -> {
			Pricing.QuotedLine priced = byVariant.get(line.getVariantId());
			return new CartLineResponse(line.getId(), line.getVariantId(), priced.productName(), priced.sku(), priced.unitPrice(),
					priced.quantity(), priced.lineTotal(), priced.available(), stock.getOrDefault(line.getVariantId(), 0));
		}).toList();
		return new CartResponse(cartId, userId, answered, quote.subtotal());
	}

}
