package com.ecommerce.store.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.Discount;

public interface DiscountRepository extends JpaRepository<Discount, Long> {

	/** Active and inside their dates at that moment, on the product or on one of the categories (never empty). */
	@Query("""
			select d from Discount d
			where d.active and d.validFrom <= :now and d.validTo > :now
			  and (d.productId = :productId or d.categoryId in :categoryIds)
			order by d.createdAt""")
	List<Discount> findApplying(Long productId, Collection<Long> categoryIds, Instant now);

	/** The same for many products at once; neither collection may be empty. */
	@Query("""
			select d from Discount d
			where d.active and d.validFrom <= :now and d.validTo > :now
			  and (d.productId in :productIds or d.categoryId in :categoryIds)""")
	List<Discount> findApplyingToAny(Collection<Long> productIds, Collection<Long> categoryIds, Instant now);

}
