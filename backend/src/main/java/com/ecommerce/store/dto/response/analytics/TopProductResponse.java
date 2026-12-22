package com.ecommerce.store.dto.response.analytics;

import java.math.BigDecimal;

public record TopProductResponse(Long productVariantId, String sku, String productName, long unitsSold, BigDecimal revenue) {
}
