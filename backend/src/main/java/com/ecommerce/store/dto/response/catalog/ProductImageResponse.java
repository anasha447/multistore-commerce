package com.ecommerce.store.dto.response.catalog;

import com.ecommerce.store.model.catalog.ProductImage;

public record ProductImageResponse(Long id, Long productId, Long variantId, String url, String altText, int displayOrder,
		boolean primary) {

	public static ProductImageResponse from(ProductImage image) {
		return new ProductImageResponse(image.getId(), image.getProductId(), image.getVariantId(), image.getUrl(),
				image.getAltText(), image.getDisplayOrder(), image.isPrimary());
	}

}
