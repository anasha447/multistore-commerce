package com.ecommerce.store.service.interfaces.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.catalog.ProductRequest;
import com.ecommerce.store.dto.response.catalog.ProductResponse;

/** Products. Lists show active ones, newest first unless asked otherwise; reads by id or slug also show inactive ones. */
public interface ProductService {

	/** categoryId filters exactly that category, not its children. */
	/** Active products; with {@code includeInactive}, staff also get inactive ones, read live. Others: active only. */
	Page<ProductResponse> list(Long categoryId, boolean includeSubcategories, boolean includeInactive, Pageable pageable);

	ProductResponse get(Long id);

	ProductResponse bySlug(String slug);

	/** Also creates the default variant with a generated SKU and stockQuantity (0 if missing). */
	ProductResponse create(ProductRequest request);

	/** Saving makes it active again; stockQuantity is ignored. */
	ProductResponse update(Long id, ProductRequest request);

	/** Makes it inactive; nothing is deleted. */
	void delete(Long id);

}
