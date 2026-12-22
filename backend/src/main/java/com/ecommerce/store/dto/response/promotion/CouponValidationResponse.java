package com.ecommerce.store.dto.response.promotion;

import java.math.BigDecimal;
import com.ecommerce.store.model.enums.DiscountType;

/** discountAmount is 0.00 when not valid; type and value are null when there is no such coupon. */
public record CouponValidationResponse(boolean valid, String code, DiscountType discountType, BigDecimal discountValue,
		BigDecimal discountAmount, String message) {
}
