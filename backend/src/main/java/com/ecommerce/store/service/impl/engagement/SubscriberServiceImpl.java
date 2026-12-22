package com.ecommerce.store.service.impl.engagement;

import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.dto.request.engagement.SubscribeRequest;
import com.ecommerce.store.dto.response.engagement.SubscribeResponse;
import com.ecommerce.store.dto.response.engagement.SubscriberResponse;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.engagement.Subscriber;
import com.ecommerce.store.repository.engagement.SubscriberRepository;
import com.ecommerce.store.service.interfaces.engagement.SubscriberService;
import com.ecommerce.store.service.support.Paging;

@Service
@RequiredArgsConstructor
class SubscriberServiceImpl implements SubscriberService {

	private static final String MESSAGE = "You're on the list.";

	private final SubscriberRepository subscribers;

	private final Clock clock;

	/** No code, and the same answer for a known email: anybody may type anybody's, or an invented one. */
	@Override
	public SubscribeResponse subscribe(SubscribeRequest request) {
		String email = User.normaliseEmail(request.email());
		if (!subscribers.existsByEmailIgnoreCase(email)) {
			Subscriber subscriber = new Subscriber();
			subscriber.setEmail(email);
			subscriber.setSource("newsletter");
			subscriber.setCreatedAt(clock.instant());
			try {
				subscribers.saveAndFlush(subscriber);
			}
			catch (DataIntegrityViolationException ex) {
				// signed up at the same moment by another request
				if (!subscribers.existsByEmailIgnoreCase(email)) {
					throw ex;
				}
			}
		}
		return new SubscribeResponse(email, null, 0, MESSAGE);
	}

	@Override
	@Transactional(readOnly = true)
	public Page<SubscriberResponse> list(Pageable pageable) {
		return subscribers.findAll(Paging.sorted(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), "createdAt", "email"))
			.map(SubscriberResponse::from);
	}

}
