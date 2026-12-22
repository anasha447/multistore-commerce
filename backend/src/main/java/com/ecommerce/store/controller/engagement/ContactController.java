package com.ecommerce.store.controller.engagement;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.engagement.ContactQueryRequest;
import com.ecommerce.store.dto.request.engagement.ContactQueryStatusRequest;
import com.ecommerce.store.dto.request.engagement.SubscribeRequest;
import com.ecommerce.store.dto.response.engagement.ContactQueryResponse;
import com.ecommerce.store.dto.response.engagement.SubscribeResponse;
import com.ecommerce.store.dto.response.engagement.SubscriberResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.service.interfaces.engagement.ContactService;
import com.ecommerce.store.service.interfaces.engagement.SubscriberService;

@RestController
@RequiredArgsConstructor
class ContactController {

	private final ContactService contactService;

	private final SubscriberService subscriberService;

	@PostMapping("/api/contact")
	@ResponseStatus(HttpStatus.CREATED)
	@RateLimited({ RateLimitRule.FORM, RateLimitRule.FORM_DAY })
	ContactQueryResponse contact(@Valid @RequestBody ContactQueryRequest request) {
		return contactService.create(request);
	}

	@GetMapping("/api/contact")
	Page<ContactQueryResponse> queries(Pageable pageable) {
		return contactService.list(pageable);
	}

	@PatchMapping("/api/contact/{id}/status")
	ContactQueryResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ContactQueryStatusRequest request) {
		return contactService.changeStatus(id, request);
	}

	@PostMapping("/api/subscribers")
	@ResponseStatus(HttpStatus.CREATED)
	@RateLimited({ RateLimitRule.FORM, RateLimitRule.FORM_DAY })
	SubscribeResponse subscribe(@Valid @RequestBody SubscribeRequest request) {
		return subscriberService.subscribe(request);
	}

	@GetMapping("/api/subscribers")
	Page<SubscriberResponse> subscribers(Pageable pageable) {
		return subscriberService.list(pageable);
	}

}
