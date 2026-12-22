package com.ecommerce.store.dto.response.engagement;

import java.time.Instant;
import com.ecommerce.store.model.engagement.Review;

public record ReviewResponse(Long id, Long productId, Long userId, int rating, String text, Instant createdAt) {

	public static ReviewResponse from(Review review) {
		return new ReviewResponse(review.getId(), review.getProductId(), review.getUserId(), review.getRating(), review.getText(),
				review.getCreatedAt());
	}

}
