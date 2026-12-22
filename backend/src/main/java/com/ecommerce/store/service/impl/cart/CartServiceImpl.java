package com.ecommerce.store.service.impl.cart;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.request.cart.CartItemRequest;
import com.ecommerce.store.dto.request.cart.CartPriceRequest;
import com.ecommerce.store.dto.request.cart.UpdateCartItemRequest;
import com.ecommerce.store.dto.response.cart.CartLineResponse;
import com.ecommerce.store.dto.response.cart.CartLines;
import com.ecommerce.store.dto.response.cart.CartResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.cart.CartItem;
import com.ecommerce.store.model.catalog.Product;
import com.ecommerce.store.model.catalog.ProductVariant;
import com.ecommerce.store.repository.cart.CartItemRepository;
import com.ecommerce.store.repository.cart.CartRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.service.interfaces.cart.CartReadService;
import com.ecommerce.store.service.interfaces.cart.CartService;
import com.ecommerce.store.service.interfaces.cart.PricingService;
import com.ecommerce.store.service.interfaces.catalog.InventoryService;
import com.ecommerce.store.service.support.Pricing;

@Service
@RequiredArgsConstructor
class CartServiceImpl implements CartService {

	private final CartRepository carts;

	private final CartItemRepository items;

	private final ProductVariantRepository variants;

	private final ProductRepository products;

	private final PricingService pricing;

	private final InventoryService inventory;

	private final CartReadService reads;

	private final TransactionTemplate transaction;

	private final Clock clock;

	/**
	 * Outside a transaction: cached lines need no connection. Prices and stock are read each time, in the same few
	 * statements whatever the size of the cart.
	 */
	@Override
	public CartResponse get(Long userId) {
		CartLines cached = reads.lines(userId);
		if (cached != null) {
			return answer(userId, cached);
		}
		// no cart yet, and "none" is remembered briefly: create it and answer from Postgres meanwhile
		return answer(userId, transaction.execute(status -> lines(cartOf(userId))));
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.CART, key = "#userId")
	@Transactional
	public CartResponse add(Long userId, CartItemRequest request) {
		Long variantId = request.productVariantId();
		if (!sellable(variantId)) {
			throw ApiException.badRequest("Variant is not available: " + variantId);
		}
		Long cartId = cartOf(userId);
		items.add(BaseEntity.newId(), cartId, variantId, request.quantity(), Pricing.MAX_UNITS, clock.instant());
		carts.touch(cartId, clock.instant());
		return answer(userId, lines(cartId));
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.CART, key = "#userId")
	@Transactional
	public CartResponse update(Long userId, Long itemId, UpdateCartItemRequest request) {
		CartItem item = owned(userId, itemId);
		item.setQuantity(request.quantity());
		items.flush();
		carts.touch(item.getCartId(), clock.instant());
		return answer(userId, lines(item.getCartId()));
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.CART, key = "#userId")
	@Transactional
	public void remove(Long userId, Long itemId) {
		CartItem item = owned(userId, itemId);
		items.delete(item);
		carts.touch(item.getCartId(), clock.instant());
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.CART, key = "#userId")
	@Transactional
	public void clear(Long userId) {
		carts.findIdByUserId(userId).ifPresent(items::deleteLines);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Pricing.Line> checkoutLines(Long userId) {
		return carts.findIdByUserId(userId)
			.map(cartId -> items.findLines(cartId).stream().map(item -> new Pricing.Line(item.getVariantId(), item.getQuantity())).toList())
			.orElse(List.of());
	}

	@Override
	@Transactional(readOnly = true)
	public CartResponse price(CartPriceRequest request) {
		List<Pricing.Line> lines = request.items()
			.stream()
			.map(item -> new Pricing.Line(item.productVariantId(), item.quantity()))
			.toList();
		Priced priced = priced(lines);
		return new CartResponse(null, null, priced.lines(variantId -> variantId), priced.quote().subtotal());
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

	private CartLines lines(Long cartId) {
		return new CartLines(cartId, items.findLines(cartId).stream().map(CartLines.Line::from).toList());
	}

	/** Fresh prices and stock for the lines, in the order they were added. */
	private CartResponse answer(Long userId, CartLines cart) {
		Map<Long, Long> itemIds = new HashMap<>();
		List<Pricing.Line> lines = cart.lines().stream().map(line -> {
			itemIds.put(line.variantId(), line.id());
			return new Pricing.Line(line.variantId(), line.quantity());
		}).toList();
		Priced priced = priced(lines);
		return new CartResponse(cart.cartId(), userId, priced.lines(itemIds::get), priced.quote().subtotal());
	}

	/** The one way a cart and a guest basket are priced, so both always agree. */
	private Priced priced(List<Pricing.Line> lines) {
		Pricing.Quote quote = pricing.quote(lines);
		List<Long> ids = quote.lines().stream().map(Pricing.QuotedLine::variantId).toList();
		return new Priced(quote, ids.isEmpty() ? Map.of() : inventory.levels(ids));
	}

	private record Priced(Pricing.Quote quote, Map<Long, Integer> stock) {

		/** lineId: from the variant id to the id the line is shown with. */
		List<CartLineResponse> lines(Function<Long, Long> lineId) {
			return quote.lines().stream().map(line -> new CartLineResponse(lineId.apply(line.variantId()), line.variantId(),
					line.productName(), line.sku(), line.unitPrice(), line.quantity(), line.lineTotal(), line.available(),
					stock.getOrDefault(line.variantId(), 0)))
				.toList();
		}

	}

}
