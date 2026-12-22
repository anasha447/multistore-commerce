package com.ecommerce.store.repository.cart;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.cart.Cart;

public interface CartRepository extends JpaRepository<Cart, Long> {

	@Query("select c.id from Cart c where c.userId = :userId")
	Optional<Long> findIdByUserId(Long userId);

	/** Two first requests at once still give one cart. */
	@Modifying
	@Query(nativeQuery = true, value = """
			insert into carts (id, user_id, created_at, updated_at) values (:id, :userId, :now, :now)
			on conflict (user_id) do nothing""")
	int addIfMissing(Long id, Long userId, Instant now);

	/** Carts untouched for long are removed by a job (DATA-MODEL.md). */
	@Modifying
	@Query("update Cart c set c.updatedAt = :now where c.id = :id")
	int touch(Long id, Instant now);

}
