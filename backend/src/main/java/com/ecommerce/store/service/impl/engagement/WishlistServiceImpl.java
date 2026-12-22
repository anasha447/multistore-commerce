package com.ecommerce.store.service.impl.engagement;

import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.request.engagement.WishlistItemRequest;
import com.ecommerce.store.dto.response.engagement.WishlistItemResponse;
import com.ecommerce.store.dto.response.engagement.WishlistResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.engagement.WishlistItem;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.repository.engagement.WishlistItemRepository;
import com.ecommerce.store.repository.engagement.WishlistRepository;
import com.ecommerce.store.service.interfaces.engagement.WishlistService;

@Service
@RequiredArgsConstructor
class WishlistServiceImpl implements WishlistService {

	private final WishlistRepository wishlists;

	private final WishlistItemRepository items;

	private final ProductVariantRepository variants;

	private final TransactionTemplate transaction;

	private final Clock clock;

	/** The key is the account from the verified token, so one account never sees another's list. */
	@Override
	@Cacheable(cacheNames = CacheNames.WISHLIST, key = "#userId", sync = true)
	@Transactional(readOnly = true)
	public WishlistResponse get(Long userId) {
		return new WishlistResponse(userId, items.findNewestFirst(userId).stream().map(WishlistItemResponse::from).toList());
	}

	/** The same variant added twice at once still answers 409, not a database error. */
	@Override
	@CacheEvict(cacheNames = CacheNames.WISHLIST, key = "#userId")
	public WishlistItemResponse add(Long userId, WishlistItemRequest request) {
		Long variantId = request.productVariantId();
		try {
			return transaction.execute(status -> {
				if (!variants.existsById(variantId)) {
					throw ApiException.badRequest("Variant not found: " + variantId);
				}
				Instant now = clock.instant();
				Long wishlistId = wishlists.findIdByUserId(userId).orElseGet(() -> {
					wishlists.addIfMissing(BaseEntity.newId(), userId, now);
					return wishlists.findIdByUserId(userId).orElseThrow();
				});
				if (items.existsByWishlistIdAndVariantId(wishlistId, variantId)) {
					throw already(variantId);
				}
				WishlistItem item = new WishlistItem();
				item.setWishlistId(wishlistId);
				item.setVariantId(variantId);
				item.setAddedAt(now);
				return WishlistItemResponse.from(items.saveAndFlush(item));
			});
		}
		catch (DataIntegrityViolationException ex) {
			throw already(variantId);
		}
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.WISHLIST, key = "#userId")
	@Transactional
	public void remove(Long userId, Long itemId) {
		items.delete(items.findOwned(itemId, userId)
			.orElseThrow(() -> ApiException.notFound("Wishlist item not found: " + itemId)));
	}

	private static ApiException already(Long variantId) {
		return ApiException.conflict("Variant already in wishlist: " + variantId);
	}

}
