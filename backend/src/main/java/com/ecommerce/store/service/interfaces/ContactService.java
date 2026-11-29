package com.ecommerce.store.service.interfaces;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.ContactQueryRequest;
import com.ecommerce.store.dto.request.ContactQueryStatusRequest;
import com.ecommerce.store.dto.response.ContactQueryResponse;

/** Owns contact queries. Stored OPEN; staff set OPEN or RESOLVED. */
public interface ContactService {

	ContactQueryResponse create(ContactQueryRequest request);

	/** Newest first. */
	Page<ContactQueryResponse> list(Pageable pageable);

	ContactQueryResponse changeStatus(Long id, ContactQueryStatusRequest request);

}
