package com.ecommerce.store.dto.response.engagement;

import java.time.Instant;
import com.ecommerce.store.model.engagement.ContactQuery;
import com.ecommerce.store.model.enums.ContactQueryStatus;

public record ContactQueryResponse(Long id, String email, String queryType, String message, ContactQueryStatus status,
		Instant createdAt) {

	public static ContactQueryResponse from(ContactQuery query) {
		return new ContactQueryResponse(query.getId(), query.getEmail(), query.getQueryType(), query.getMessage(), query.getStatus(),
				query.getCreatedAt());
	}

}
