package com.ecommerce.store.repository.catalog;

import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.catalog.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

	Page<Product> findByActiveTrue(Pageable pageable);

	Page<Product> findByActiveTrueAndCategoryId(Long categoryId, Pageable pageable);

	Page<Product> findByCategoryId(Long categoryId, Pageable pageable);

	Page<Product> findByActiveTrueAndCategoryIdIn(Collection<Long> categoryIds, Pageable pageable);

	Page<Product> findByCategoryIdIn(Collection<Long> categoryIds, Pageable pageable);

	Optional<Product> findBySlug(String slug);

	boolean existsBySlug(String slug);

	boolean existsBySlugAndIdNot(String slug, Long id);

}
