package com.ecommerce.store.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import com.ecommerce.store.model.Discount;
import com.ecommerce.store.model.enums.DiscountType;

public record DiscountResponse(Long id, Long productId, Long categoryId, DiscountType type, BigDecimal value,
		Instant validFrom, Instant validTo, boolean active, Long createdBy) {

	public static DiscountResponse from(Discount discount) {
		return new DiscountResponse(discount.getId(), discount.getProductId(), discount.getCategoryId(), discount.getType(),
				discount.getValue(), discount.getValidFrom(), discount.getValidTo(), discount.isActive(),
				discount.getCreatedBy());
	}

}
