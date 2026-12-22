package com.ecommerce.store.dto.response.promotion;

import java.math.BigDecimal;
import java.time.Instant;
import com.ecommerce.store.model.enums.DiscountType;
import com.ecommerce.store.model.promotion.Coupon;

public record CouponResponse(Long id, String code, DiscountType discountType, BigDecimal discountValue, BigDecimal minSpend,
		Integer maxUses, int usedCount, Integer perUserLimit, Instant validFrom, Instant validUntil, boolean active) {

	public static CouponResponse from(Coupon coupon) {
		return new CouponResponse(coupon.getId(), coupon.getCode(), coupon.getDiscountType(), coupon.getDiscountValue(),
				coupon.getMinSpend(), coupon.getMaxUses(), coupon.getUsedCount(), coupon.getPerUserLimit(), coupon.getValidFrom(),
				coupon.getValidUntil(), coupon.isActive());
	}

}
