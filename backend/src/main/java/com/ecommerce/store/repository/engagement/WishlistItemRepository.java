package com.ecommerce.store.repository.engagement;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.engagement.WishlistItem;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

	@Query("select i from WishlistItem i where i.wishlistId in (select w.id from Wishlist w where w.userId = :userId) order by i.addedAt desc")
	List<WishlistItem> findNewestFirst(Long userId);

	boolean existsByWishlistIdAndVariantId(Long wishlistId, Long variantId);

	/** Only an item of this account: someone else's answers as missing. */
	@Query("select i from WishlistItem i where i.id = :id and i.wishlistId in (select w.id from Wishlist w where w.userId = :userId)")
	Optional<WishlistItem> findOwned(Long id, Long userId);

}
