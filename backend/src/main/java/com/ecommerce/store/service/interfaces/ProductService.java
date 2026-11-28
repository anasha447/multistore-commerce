package com.ecommerce.store.service.interfaces;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.ProductRequest;
import com.ecommerce.store.dto.response.ProductResponse;

/** Products. Lists show active ones, newest first unless asked otherwise; reads by id or slug also show inactive ones. */
public interface ProductService {

	/** categoryId filters exactly that category, not its children. */
	Page<ProductResponse> list(Long categoryId, Pageable pageable);

	ProductResponse get(Long id);

	ProductResponse bySlug(String slug);

	/** Also creates the default variant with a generated SKU and stockQuantity (0 if missing). */
	ProductResponse create(ProductRequest request);

	/** Saving makes it active again; stockQuantity is ignored. */
	ProductResponse update(Long id, ProductRequest request);

	/** Makes it inactive; nothing is deleted. */
	void delete(Long id);

}
