package com.ecommerce.store.service.impl.order;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.payment.PaymentProvider;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.order.PaymentAttempt;
import com.ecommerce.store.repository.order.PaymentAttemptRepository;
import com.ecommerce.store.service.interfaces.order.PaymentService;

@Service
@RequiredArgsConstructor
class PaymentServiceImpl implements PaymentService {

	private static final String CURRENCY = "INR";

	private final List<PaymentProvider> providers;

	private final PaymentAttemptRepository attempts;

	private final Clock clock;

	@Override
	public Map<String, List<PaymentMethod>> methods() {
		return Map.of("methods", providers.stream().map(PaymentProvider::method).toList());
	}

	@Override
	public void checkOffered(PaymentMethod method) {
		provider(method);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public PaymentProvider.Started start(Long orderId, String orderNumber, PaymentMethod method, BigDecimal amount) {
		PaymentProvider provider = provider(method);
		PaymentProvider.Started started = provider.start(orderNumber, amount);
		Instant now = clock.instant();
		PaymentAttempt attempt = new PaymentAttempt();
		attempt.setOrderId(orderId);
		attempt.setProvider(provider.name());
		attempt.setProviderRef(started.providerRef());
		attempt.setAmount(amount);
		attempt.setCurrency(CURRENCY);
		attempt.setStatus(started.paymentStatus());
		attempt.setCreatedAt(now);
		attempt.setUpdatedAt(now);
		attempts.save(attempt);
		return started;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void refund(Long orderId) {
		move(orderId, PaymentStatus.COMPLETED, PaymentStatus.REFUNDED);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void complete(Long orderId) {
		move(orderId, PaymentStatus.PENDING, PaymentStatus.COMPLETED);
	}

	private void move(Long orderId, PaymentStatus from, PaymentStatus to) {
		attempts.findByOrderId(orderId).stream().filter(attempt -> attempt.getStatus() == from).forEach(attempt -> {
			attempt.setStatus(to);
			attempt.setUpdatedAt(clock.instant());
		});
	}

	private PaymentProvider provider(PaymentMethod method) {
		Optional<PaymentProvider> offered = providers.stream().filter(provider -> provider.method() == method).findFirst();
		return offered.orElseThrow(() -> ApiException.badRequest("Payment method not available: " + method));
	}

}
