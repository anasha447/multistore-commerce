package com.ecommerce.store.service.impl.engagement;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.request.engagement.ReviewRequest;
import com.ecommerce.store.dto.response.engagement.ReviewPage;
import com.ecommerce.store.dto.response.engagement.ReviewResponse;
import com.ecommerce.store.dto.response.engagement.ReviewSummaryResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.engagement.Review;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.engagement.ReviewRepository;
import com.ecommerce.store.security.request.Caller;
import com.ecommerce.store.service.interfaces.engagement.ReviewReadService;
import com.ecommerce.store.service.interfaces.engagement.ReviewService;
import com.ecommerce.store.service.support.Paging;

@Service
@RequiredArgsConstructor
class ReviewServiceImpl implements ReviewService {

	private static final String TAKEN = "You have already reviewed this product";

	private final ReviewRepository reviews;

	private final ProductRepository products;

	private final ReviewReadService reads;

	private final Caller caller;

	private final TransactionTemplate transaction;

	private final Clock clock;

	@Override
	public Page<ReviewResponse> list(Long productId, Pageable pageable) {
		Pageable page = Paging.sorted(pageable, Sort.by("createdAt"), "createdAt", "rating");
		ReviewPage found = Optional.ofNullable(reads.page(productId, page)).orElseThrow(ReviewServiceImpl::noProduct);
		return new PageImpl<>(found.content(), page, found.totalElements());
	}

	@Override
	public ReviewSummaryResponse summary(Long productId) {
		return Optional.ofNullable(reads.summary(productId)).orElseThrow(ReviewServiceImpl::noProduct);
	}

	/** Two first reviews at the same moment still give one, and the other the same 409. */
	@Override
	@CacheEvict(cacheNames = { CacheNames.REVIEWS, CacheNames.REVIEW_SUMMARY }, allEntries = true)
	public ReviewResponse create(Long userId, Long productId, ReviewRequest request) {
		try {
			return transaction.execute(status -> {
				if (!products.existsById(productId)) {
					throw noProduct();
				}
				if (reviews.existsByProductIdAndUserId(productId, userId)) {
					throw ApiException.conflict(TAKEN);
				}
				Instant now = clock.instant();
				Review review = new Review();
				review.setProductId(productId);
				review.setUserId(userId);
				review.setRating(request.rating());
				review.setText(blankToNull(request.text()));
				review.setCreatedAt(now);
				review.setUpdatedAt(now);
				return ReviewResponse.from(reviews.saveAndFlush(review));
			});
		}
		catch (DataIntegrityViolationException ex) {
			throw reviews.existsByProductIdAndUserId(productId, userId) ? ApiException.conflict(TAKEN) : ex;
		}
	}

	@Override
	@CacheEvict(cacheNames = { CacheNames.REVIEWS, CacheNames.REVIEW_SUMMARY }, allEntries = true)
	public ReviewResponse update(Long userId, Long reviewId, ReviewRequest request) {
		return transaction.execute(status -> {
			Review review = reviews.findByIdAndUserId(reviewId, userId).orElseThrow(ReviewServiceImpl::notFound);
			review.setRating(request.rating());
			review.setText(blankToNull(request.text()));
			review.setUpdatedAt(clock.instant());
			return ReviewResponse.from(reviews.saveAndFlush(review));
		});
	}

	@Override
	@CacheEvict(cacheNames = { CacheNames.REVIEWS, CacheNames.REVIEW_SUMMARY }, allEntries = true)
	public void delete(Long userId, Long reviewId) {
		transaction.executeWithoutResult(status -> {
			Review review = reviews.findById(reviewId)
				.filter(found -> caller.isStaff() || found.getUserId().equals(userId))
				.orElseThrow(ReviewServiceImpl::notFound);
			reviews.delete(review);
		});
	}

	private static String blankToNull(String text) {
		return (text == null || text.isBlank()) ? null : text.strip();
	}

	private static ApiException notFound() {
		return ApiException.notFound("Review not found.");
	}

	private static ApiException noProduct() {
		return ApiException.notFound("Product not found.");
	}

}
