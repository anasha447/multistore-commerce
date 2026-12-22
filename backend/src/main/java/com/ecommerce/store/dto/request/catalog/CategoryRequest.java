package com.ecommerce.store.dto.request.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(Long parentId, @NotBlank @Size(max = 255) String name, @NotBlank @Size(max = 255) String slug,
		@Size(max = 1000) String description, @Size(max = 1000) String imageUrl, int displayOrder) {
}
