package com.ecommerce.store.service.interfaces.catalog;

import java.util.List;
import com.ecommerce.store.dto.request.catalog.CategoryRequest;
import com.ecommerce.store.dto.response.catalog.CategoryResponse;

/** The category tree. Lists show active categories only, by display order, then name. */
public interface CategoryService {

	/** Top level, each with empty children. */
	List<CategoryResponse> topLevel();

	/** Nested, of any depth. */
	List<CategoryResponse> tree();

	/** Also finds an inactive category. */
	CategoryResponse get(Long id);

	/** One level down. */
	List<CategoryResponse> children(Long id);

	CategoryResponse create(CategoryRequest request);

	/** Saving makes it active again. */
	CategoryResponse update(Long id, CategoryRequest request);

	/** Makes it inactive; nothing is deleted. */
	void delete(Long id);

	boolean exists(Long id);

}
