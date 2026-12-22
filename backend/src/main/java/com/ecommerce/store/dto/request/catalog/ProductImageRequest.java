package com.ecommerce.store.dto.request.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** url: an upload of this store (/media/...) or an https:// address. */
public record ProductImageRequest(Long variantId, @NotBlank @Size(max = 2048) String url, @Size(max = 255) String altText,
		int displayOrder, boolean primary) {
}
