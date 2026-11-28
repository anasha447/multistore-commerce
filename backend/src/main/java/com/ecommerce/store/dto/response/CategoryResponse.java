package com.ecommerce.store.dto.response;

import java.util.List;
import com.ecommerce.store.model.Category;

public record CategoryResponse(Long id, Long parentId, String name, String slug, String description, String imageUrl,
		int displayOrder, boolean active, List<CategoryResponse> children) {

	public static CategoryResponse from(Category category) {
		return from(category, List.of());
	}

	public static CategoryResponse from(Category category, List<CategoryResponse> children) {
		return new CategoryResponse(category.getId(), category.getParentId(), category.getName(), category.getSlug(),
				category.getDescription(), category.getImageUrl(), category.getDisplayOrder(), category.isActive(), children);
	}

}
