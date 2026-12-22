package com.ecommerce.store.dto.request.catalog;

import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** sku is read and ignored: SKUs are generated and never change. */
public record ProductVariantRequest(@Size(max = 100) String sku, @Size(max = 50) String size, @Size(max = 50) String color,
		@DecimalMin(value = "0.0") BigDecimal priceOverride, @NotNull @Min(0) Integer stockQuantity,
		@Min(0) Integer restockLevel, @Size(max = 4000) String description) {
}
