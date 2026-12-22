package com.ecommerce.store.repository.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.catalog.ProductImage;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

	List<ProductImage> findByProductIdOrderByDisplayOrderAscCreatedAtAsc(Long productId);

	boolean existsByUrl(String url);

	/** Flushed first: the partial unique index must not see two primaries even for a moment. */
	@Modifying(flushAutomatically = true, clearAutomatically = false)
	@Query("update ProductImage i set i.primary = false where i.productId = :productId and i.primary and i.id <> :keep")
	void clearPrimary(Long productId, Long keep);

	/** Images of one product change one at a time, so two cannot both become primary. */
	@Query(nativeQuery = true, value = "select 1 from (select pg_advisory_xact_lock(:productId)) product")
	int lockProduct(Long productId);

}
