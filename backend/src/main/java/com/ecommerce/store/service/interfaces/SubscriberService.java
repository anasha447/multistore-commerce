package com.ecommerce.store.service.interfaces;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.SubscribeRequest;
import com.ecommerce.store.dto.response.SubscribeResponse;
import com.ecommerce.store.dto.response.SubscriberResponse;

/** Owns subscribers. A sign-up gives no discount code, and a repeat gets the same answer. */
public interface SubscriberService {

	SubscribeResponse subscribe(SubscribeRequest request);

	/** Newest first. */
	Page<SubscriberResponse> list(Pageable pageable);

}
