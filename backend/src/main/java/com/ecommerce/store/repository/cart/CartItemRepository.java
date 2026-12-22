package com.ecommerce.store.repository.cart;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.cart.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

	@Query("select i from CartItem i where i.cartId = :cartId order by i.addedAt")
	List<CartItem> findLines(Long cartId);

	/** Only a line of this account's cart: someone else's answers as missing. */
	@Query("select i from CartItem i where i.id = :id and i.cartId in (select c.id from Cart c where c.userId = :userId)")
	Optional<CartItem> findOwned(Long id, Long userId);

	/** A new line, or more of an existing one, never above the maximum. One statement, so two adds cannot lose one. */
	@Modifying
	@Query(nativeQuery = true, value = """
			insert into cart_items (id, cart_id, variant_id, quantity, added_at) values (:id, :cartId, :variantId, :quantity, :now)
			on conflict (cart_id, variant_id) do update set quantity = least(cart_items.quantity + excluded.quantity, :maximum)""")
	int add(Long id, Long cartId, Long variantId, int quantity, int maximum, Instant now);

	@Modifying
	@Query("delete from CartItem i where i.cartId = :cartId")
	int deleteLines(Long cartId);

}
