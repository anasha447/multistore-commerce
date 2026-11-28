package com.ecommerce.store.dto.response;

import java.math.BigDecimal;
import com.ecommerce.store.model.ProductVariant;

public record ProductVariantResponse(Long id, Long productId, String sku, String size, String color, BigDecimal priceOverride,
		BigDecimal listPrice, BigDecimal effectivePrice, int stockQuantity, Integer restockLevel, boolean active,
		boolean defaultVariant) {

	public static ProductVariantResponse from(ProductVariant variant, BigDecimal listPrice, BigDecimal effectivePrice, int stock) {
		return new ProductVariantResponse(variant.getId(), variant.getProductId(), variant.getSku(), variant.getSize(),
				variant.getColor(), variant.getPriceOverride(), listPrice, effectivePrice, stock, variant.getRestockLevel(),
				variant.isActive(), variant.isDefaultVariant());
	}

}
