package com.ecommerce.store.dto.request.promotion;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import com.ecommerce.store.model.enums.DiscountType;

/** Exactly one of productId and categoryId. active missing means true. */
public record DiscountRequest(Long productId, Long categoryId, @NotNull DiscountType type,
		@NotNull @DecimalMin(value = "0.0", inclusive = true) BigDecimal value, @NotNull Instant validFrom,
		@NotNull Instant validTo, Boolean active) {
}
