package com.ecommerce.store.dto.response.engagement;

import java.time.Instant;
import com.ecommerce.store.model.engagement.Subscriber;

public record SubscriberResponse(Long id, String email, String couponCode, Instant createdAt) {

	public static SubscriberResponse from(Subscriber subscriber) {
		return new SubscriberResponse(subscriber.getId(), subscriber.getEmail(), subscriber.getCouponCode(), subscriber.getCreatedAt());
	}

}
