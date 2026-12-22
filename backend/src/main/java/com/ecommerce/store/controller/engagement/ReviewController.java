package com.ecommerce.store.controller.engagement;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.engagement.ReviewRequest;
import com.ecommerce.store.dto.response.engagement.ReviewResponse;
import com.ecommerce.store.dto.response.engagement.ReviewSummaryResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.security.request.CurrentUserId;
import com.ecommerce.store.service.interfaces.engagement.ReviewService;

@RestController
@RequiredArgsConstructor
class ReviewController {

	private final ReviewService reviewService;

	@GetMapping("/api/products/{productId}/reviews")
	Page<ReviewResponse> list(@PathVariable Long productId, Pageable pageable) {
		return reviewService.list(productId, pageable);
	}

	@GetMapping("/api/products/{productId}/reviews/summary")
	ReviewSummaryResponse summary(@PathVariable Long productId) {
		return reviewService.summary(productId);
	}

	@PostMapping("/api/products/{productId}/reviews")
	@ResponseStatus(HttpStatus.CREATED)
	@RateLimited(RateLimitRule.REVIEW)
	ReviewResponse create(@CurrentUserId Long userId, @PathVariable Long productId, @Valid @RequestBody ReviewRequest request) {
		return reviewService.create(userId, productId, request);
	}

	@PutMapping("/api/reviews/{reviewId}")
	ReviewResponse update(@CurrentUserId Long userId, @PathVariable Long reviewId, @Valid @RequestBody ReviewRequest request) {
		return reviewService.update(userId, reviewId, request);
	}

	@DeleteMapping("/api/reviews/{reviewId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUserId Long userId, @PathVariable Long reviewId) {
		reviewService.delete(userId, reviewId);
	}

}
