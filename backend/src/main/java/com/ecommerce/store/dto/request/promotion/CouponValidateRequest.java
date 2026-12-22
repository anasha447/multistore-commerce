package com.ecommerce.store.dto.request.promotion;

import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CouponValidateRequest(@NotBlank @Size(max = 64) String code,
		@NotNull @DecimalMin(value = "0.0", inclusive = true) BigDecimal subtotal) {
}
