package com.ecommerce.store.service.interfaces.engagement;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.engagement.ContactQueryRequest;
import com.ecommerce.store.dto.request.engagement.ContactQueryStatusRequest;
import com.ecommerce.store.dto.response.engagement.ContactQueryResponse;

/** Owns contact queries. Stored OPEN; staff set OPEN or RESOLVED. */
public interface ContactService {

	ContactQueryResponse create(ContactQueryRequest request);

	/** Newest first. */
	Page<ContactQueryResponse> list(Pageable pageable);

	ContactQueryResponse changeStatus(Long id, ContactQueryStatusRequest request);

}
