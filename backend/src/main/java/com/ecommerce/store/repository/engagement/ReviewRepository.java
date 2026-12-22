package com.ecommerce.store.repository.engagement;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.engagement.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {

	Page<Review> findByProductId(Long productId, Pageable pageable);

	boolean existsByProductIdAndUserId(Long productId, Long userId);

	long countByProductId(Long productId);

	/** Null when there are none. */
	@Query("select avg(r.rating) from Review r where r.productId = :productId")
	Double averageRating(Long productId);

	Optional<Review> findByIdAndUserId(Long id, Long userId);

}
