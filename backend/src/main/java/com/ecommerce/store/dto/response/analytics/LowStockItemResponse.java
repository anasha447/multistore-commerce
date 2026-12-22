package com.ecommerce.store.dto.response.analytics;

public record LowStockItemResponse(Long variantId, String sku, int stockQuantity, int restockLevel) {
}
