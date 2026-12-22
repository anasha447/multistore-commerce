package com.ecommerce.store.service.impl.engagement;

import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.dto.request.engagement.ContactQueryRequest;
import com.ecommerce.store.dto.request.engagement.ContactQueryStatusRequest;
import com.ecommerce.store.dto.response.engagement.ContactQueryResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.engagement.ContactQuery;
import com.ecommerce.store.model.enums.ContactQueryStatus;
import com.ecommerce.store.repository.engagement.ContactQueryRepository;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.engagement.ContactService;
import com.ecommerce.store.service.support.Paging;

@Service
@RequiredArgsConstructor
class ContactServiceImpl implements ContactService {

	private final ContactQueryRepository queries;

	private final AuditService audit;

	private final Clock clock;

	@Override
	@Transactional
	public ContactQueryResponse create(ContactQueryRequest request) {
		Instant now = clock.instant();
		ContactQuery query = new ContactQuery();
		query.setEmail(User.normaliseEmail(request.email()));
		query.setQueryType(request.queryType().strip());
		query.setMessage(request.message().strip());
		query.setStatus(ContactQueryStatus.OPEN);
		query.setCreatedAt(now);
		query.setUpdatedAt(now);
		return ContactQueryResponse.from(queries.save(query));
	}

	@Override
	@Transactional(readOnly = true)
	public Page<ContactQueryResponse> list(Pageable pageable) {
		return queries.findAll(Paging.sorted(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), "createdAt", "status"))
			.map(ContactQueryResponse::from);
	}

	@Override
	@Transactional
	public ContactQueryResponse changeStatus(Long id, ContactQueryStatusRequest request) {
		ContactQuery query = queries.findById(id).orElseThrow(() -> ApiException.notFound("Contact query not found."));
		ContactQueryResponse before = ContactQueryResponse.from(query);
		query.setStatus(request.status());
		query.setUpdatedAt(clock.instant());
		ContactQueryResponse after = ContactQueryResponse.from(queries.saveAndFlush(query));
		audit.record("CONTACT_STATUS_CHANGED", "contact", id, before, after);
		return after;
	}

}
