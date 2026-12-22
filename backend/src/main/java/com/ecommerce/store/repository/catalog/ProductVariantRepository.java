package com.ecommerce.store.repository.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.catalog.ProductVariant;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

	List<ProductVariant> findByProductIdAndActiveTrueOrderByCreatedAt(Long productId);

	Optional<ProductVariant> findByProductIdAndDefaultVariantTrue(Long productId);

	boolean existsByProductIdAndDefaultVariantFalseAndActiveTrue(Long productId);

	boolean existsBySku(String sku);

	Optional<ProductVariant> findBySku(String sku);

	/** Changes to one product's variants wait for each other until commit; product ids never clash with other lock keys. */
	@Query(nativeQuery = true, value = "select 1 from (select pg_advisory_xact_lock(:productId)) product")
	int lockProduct(Long productId);

	/** New SKUs with the same start wait for each other until commit, so two cannot pick the same number. */
	@Query(nativeQuery = true, value = "select 1 from (select pg_advisory_xact_lock(hashtext(:start))) sku")
	int lockSkuStart(String start);

}
