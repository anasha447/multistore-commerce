package com.ecommerce.store.repository.promotion;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.promotion.Discount;

public interface DiscountRepository extends JpaRepository<Discount, Long> {

	/** Active and inside their dates at that moment, on the product or on one of the categories (never empty). */
	@Query("""
			select d from Discount d
			where d.active and d.validFrom <= :now and d.validTo > :now
			  and (d.productId = :productId or d.categoryId in :categoryIds)
			order by d.createdAt""")
	List<Discount> findApplying(Long productId, Collection<Long> categoryIds, Instant now);

	/** The next moment after now at which an active discount starts or ends; null when none will. */
	@Query("""
			select min(case when d.validFrom > :now then d.validFrom else d.validTo end) from Discount d
			where d.active and d.validTo > :now""")
	Instant findNextChange(Instant now);

	/** The same for many products at once; neither collection may be empty. */
	@Query("""
			select d from Discount d
			where d.active and d.validFrom <= :now and d.validTo > :now
			  and (d.productId in :productIds or d.categoryId in :categoryIds)""")
	List<Discount> findApplyingToAny(Collection<Long> productIds, Collection<Long> categoryIds, Instant now);

}
