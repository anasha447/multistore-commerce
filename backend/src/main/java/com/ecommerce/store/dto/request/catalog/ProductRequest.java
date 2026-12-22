package com.ecommerce.store.dto.request.catalog;

import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** stockQuantity matters on create only: it is the default variant's stock. */
public record ProductRequest(@NotNull Long categoryId, @NotBlank @Size(max = 255) String name,
		@NotBlank @Size(max = 255) String slug, @Size(max = 4000) String description,
		@NotNull @DecimalMin(value = "0.0", inclusive = true) BigDecimal basePrice, @Size(max = 255) String brand,
		@Min(0) Integer stockQuantity) {
}
