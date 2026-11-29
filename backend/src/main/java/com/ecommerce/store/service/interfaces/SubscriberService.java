package com.ecommerce.store.service.interfaces;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.SubscribeRequest;
import com.ecommerce.store.dto.response.SubscribeResponse;
import com.ecommerce.store.dto.response.SubscriberResponse;

/** Owns subscribers. The first sign-up of an email gets a welcome code; a repeat never sees it again. */
public interface SubscriberService {

	SubscribeResponse subscribe(SubscribeRequest request);

	/** Newest first. */
	Page<SubscriberResponse> list(Pageable pageable);

}
