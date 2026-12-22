package com.ecommerce.store.service.interfaces.engagement;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.engagement.ReviewRequest;
import com.ecommerce.store.dto.response.engagement.ReviewResponse;
import com.ecommerce.store.dto.response.engagement.ReviewSummaryResponse;

/** Owns reviews. One per account per product; the author edits, the author or staff delete. */
public interface ReviewService {

	Page<ReviewResponse> list(Long productId, Pageable pageable);

	ReviewSummaryResponse summary(Long productId);

	ReviewResponse create(Long userId, Long productId, ReviewRequest request);

	ReviewResponse update(Long userId, Long reviewId, ReviewRequest request);

	void delete(Long userId, Long reviewId);

}
