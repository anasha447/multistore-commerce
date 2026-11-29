package com.ecommerce.store.service.impl;

import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.dto.request.SubscribeRequest;
import com.ecommerce.store.dto.response.SubscribeResponse;
import com.ecommerce.store.dto.response.SubscriberResponse;
import com.ecommerce.store.model.Subscriber;
import com.ecommerce.store.model.User;
import com.ecommerce.store.repository.SubscriberRepository;
import com.ecommerce.store.service.Paging;
import com.ecommerce.store.service.Subscribed;
import com.ecommerce.store.service.interfaces.CouponService;
import com.ecommerce.store.service.interfaces.SubscriberService;

@Service
@RequiredArgsConstructor
class SubscriberServiceImpl implements SubscriberService {

	static final int WELCOME_PERCENT = 15;

	private static final String WELCOME = "Welcome aboard! Use this code for 15% off your first order.";

	private static final String ALREADY = "You're already on the list \u2014 your welcome code was issued when you first signed up.";

	private final SubscriberRepository subscribers;

	private final CouponService coupons;

	private final TransactionTemplate transaction;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	/** Subscriber and coupon in one transaction. Two first sign-ups at once: one code, the other the repeat answer. */
	@Override
	public SubscribeResponse subscribe(SubscribeRequest request) {
		String email = User.normaliseEmail(request.email());
		try {
			return transaction.execute(status -> {
				if (subscribers.existsByEmailIgnoreCase(email)) {
					return again(email);
				}
				String code = coupons.issueWelcome(WELCOME_PERCENT);
				Subscriber subscriber = new Subscriber();
				subscriber.setEmail(email);
				subscriber.setCouponCode(code);
				subscriber.setSource("newsletter");
				subscriber.setCreatedAt(clock.instant());
				subscribers.saveAndFlush(subscriber);
				events.publishEvent(new Subscribed(subscriber.getId()));
				return new SubscribeResponse(email, code, WELCOME_PERCENT, WELCOME);
			});
		}
		catch (DataIntegrityViolationException ex) {
			if (subscribers.existsByEmailIgnoreCase(email)) {
				return again(email);
			}
			throw ex;
		}
	}

	@Override
	@Transactional(readOnly = true)
	public Page<SubscriberResponse> list(Pageable pageable) {
		return subscribers.findAll(Paging.sorted(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), "createdAt", "email"))
			.map(SubscriberResponse::from);
	}

	private static SubscribeResponse again(String email) {
		return new SubscribeResponse(email, null, WELCOME_PERCENT, ALREADY);
	}

}
