package com.ecommerce.store.service.interfaces.engagement;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.engagement.SubscribeRequest;
import com.ecommerce.store.dto.response.engagement.SubscribeResponse;
import com.ecommerce.store.dto.response.engagement.SubscriberResponse;

/** Owns subscribers. A sign-up gives no discount code, and a repeat gets the same answer. */
public interface SubscriberService {

	SubscribeResponse subscribe(SubscribeRequest request);

	/** Newest first. */
	Page<SubscriberResponse> list(Pageable pageable);

}
