package com.ecommerce.store.dto.request.promotion;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.ecommerce.store.model.enums.DiscountType;

/** active missing means true. */
public record CouponRequest(@NotBlank @Size(max = 64) String code, @NotNull DiscountType discountType,
		@NotNull @DecimalMin(value = "0.0", inclusive = true) BigDecimal discountValue,
		@DecimalMin(value = "0.0", inclusive = true) BigDecimal minSpend, @Min(1) Integer maxUses, @Min(1) Integer perUserLimit,
		@NotNull Instant validFrom, @NotNull Instant validUntil, Boolean active) {
}
