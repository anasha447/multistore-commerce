package com.ecommerce.store.repository.engagement;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.engagement.Wishlist;

public interface WishlistRepository extends JpaRepository<Wishlist, Long> {

	@Query("select w.id from Wishlist w where w.userId = :userId")
	Optional<Long> findIdByUserId(Long userId);

	/** Two first uses at once still give one wishlist. */
	@Modifying
	@Query(nativeQuery = true, value = """
			insert into wishlists (id, user_id, created_at) values (:id, :userId, :now)
			on conflict (user_id) do nothing""")
	int addIfMissing(Long id, Long userId, Instant now);

}
