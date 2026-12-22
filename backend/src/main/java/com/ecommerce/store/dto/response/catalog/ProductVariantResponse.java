package com.ecommerce.store.dto.response.catalog;

import java.math.BigDecimal;
import com.ecommerce.store.model.catalog.ProductVariant;

public record ProductVariantResponse(Long id, Long productId, String sku, String size, String color, BigDecimal priceOverride,
		BigDecimal listPrice, BigDecimal effectivePrice, int stockQuantity, Integer restockLevel, boolean active,
		boolean defaultVariant, String description) {

	/** The same answer with today's stock: the catalog part is cached apart from the stock. */
	public ProductVariantResponse withStock(int stock) {
		return new ProductVariantResponse(id, productId, sku, size, color, priceOverride, listPrice, effectivePrice, stock,
				restockLevel, active, defaultVariant, description);
	}

	public static ProductVariantResponse from(ProductVariant variant, BigDecimal listPrice, BigDecimal effectivePrice, int stock) {
		return new ProductVariantResponse(variant.getId(), variant.getProductId(), variant.getSku(), variant.getSize(),
				variant.getColor(), variant.getPriceOverride(), listPrice, effectivePrice, stock, variant.getRestockLevel(),
				variant.isActive(), variant.isDefaultVariant(), variant.getDescription());
	}

}
