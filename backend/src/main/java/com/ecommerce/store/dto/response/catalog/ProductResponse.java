package com.ecommerce.store.dto.response.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import com.ecommerce.store.model.catalog.Product;

public record ProductResponse(Long id, Long categoryId, String name, String slug, String description, BigDecimal basePrice,
		String brand, boolean active, Instant createdAt) {

	public static ProductResponse from(Product product) {
		return new ProductResponse(product.getId(), product.getCategoryId(), product.getName(), product.getSlug(),
				product.getDescription(), product.getBasePrice(), product.getBrand(), product.isActive(), product.getCreatedAt());
	}

}
