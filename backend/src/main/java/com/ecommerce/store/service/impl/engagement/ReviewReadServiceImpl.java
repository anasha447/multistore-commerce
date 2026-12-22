package com.ecommerce.store.service.impl.engagement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.response.engagement.ReviewPage;
import com.ecommerce.store.dto.response.engagement.ReviewResponse;
import com.ecommerce.store.dto.response.engagement.ReviewSummaryResponse;
import com.ecommerce.store.model.engagement.Review;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.engagement.ReviewRepository;
import com.ecommerce.store.service.interfaces.engagement.ReviewReadService;

/** Reads only; ReviewService owns the table and clears these caches after its commits. */
@Service
@RequiredArgsConstructor
class ReviewReadServiceImpl implements ReviewReadService {

	private final ReviewRepository reviews;

	private final ProductRepository products;

	@Override
	@Cacheable(cacheNames = CacheNames.REVIEWS,
			key = "#productId + ':' + #pageable.pageNumber + ':' + #pageable.pageSize + ':' + #pageable.sort", sync = true)
	@Transactional(readOnly = true)
	public ReviewPage page(Long productId, Pageable pageable) {
		if (!products.existsById(productId)) {
			return null;
		}
		Page<Review> found = reviews.findByProductId(productId, pageable);
		return new ReviewPage(found.map(ReviewResponse::from).getContent(), found.getTotalElements());
	}

	@Override
	@Cacheable(cacheNames = CacheNames.REVIEW_SUMMARY, key = "#productId", sync = true)
	@Transactional(readOnly = true)
	public ReviewSummaryResponse summary(Long productId) {
		if (!products.existsById(productId)) {
			return null;
		}
		Double average = reviews.averageRating(productId);
		double rounded = (average == null) ? 0 : BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP).doubleValue();
		return new ReviewSummaryResponse(productId, rounded, reviews.countByProductId(productId));
	}

}
