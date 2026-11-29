package com.ecommerce.store.dto.response;

import java.time.Instant;
import com.ecommerce.store.model.Subscriber;

public record SubscriberResponse(Long id, String email, String couponCode, Instant createdAt) {

	public static SubscriberResponse from(Subscriber subscriber) {
		return new SubscriberResponse(subscriber.getId(), subscriber.getEmail(), subscriber.getCouponCode(), subscriber.getCreatedAt());
	}

}
