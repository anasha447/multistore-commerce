package com.ecommerce.store.service.interfaces.engagement;

import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.response.engagement.ReviewPage;
import com.ecommerce.store.dto.response.engagement.ReviewSummaryResponse;

/** Public review reads, answered from Redis when they can be. Null when the product does not exist. */
public interface ReviewReadService {

	/** The pageable is already checked: sort fields are known. */
	ReviewPage page(Long productId, Pageable pageable);

	ReviewSummaryResponse summary(Long productId);

}
