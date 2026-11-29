package com.ecommerce.store.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import com.ecommerce.store.config.MailSettings;
import com.ecommerce.store.config.Mailer;
import com.ecommerce.store.config.Mailer.Mail;
import com.ecommerce.store.model.Order;
import com.ecommerce.store.model.User;
import com.ecommerce.store.model.enums.MailStatus;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.repository.OrderItemRepository;
import com.ecommerce.store.repository.OrderRepository;
import com.ecommerce.store.repository.SentMailRepository;
import com.ecommerce.store.repository.UserRepository;
import com.ecommerce.store.service.OrderCancelled;
import com.ecommerce.store.service.OrderPlaced;
import com.ecommerce.store.service.OrderStatusChanged;
import com.ecommerce.store.service.interfaces.NotificationService;

/**
 * Listens after commit on its own thread, without a transaction around the send (ARCHITECTURE section 6: a
 * plain {@code @TransactionalEventListener}, because {@code @ApplicationModuleListener} would open one). The
 * event registry marks a delivery done when the method returns; a failed send throws, so it stays open and is
 * tried again. {@code sent_mail} makes a second delivery send nothing.
 */
@Service
@RequiredArgsConstructor
@Slf4j
class NotificationServiceImpl implements NotificationService {

	/** A copy that took a mail this long ago and never finished it has died; another may send it. */
	private static final Duration STALE = Duration.ofMinutes(10);

	private final OrderRepository orders;

	private final OrderItemRepository items;

	private final UserRepository users;

	private final SentMailRepository sent;

	private final Mailer mailer;

	private final MailSettings store;

	private final MeterRegistry meters;

	private final Clock clock;

	@Override
	@Async
	@TransactionalEventListener
	public void orderPlaced(OrderPlaced event) {
		Order order = orders.findById(event.orderId()).orElseThrow();
		recipient(order).ifPresent(to -> send("ORDER_PLACED", "order-placed:" + order.getId(),
				MailTemplates.orderPlaced(store, to, order, items.findByOrderIdOrderByLineNo(order.getId()))));
	}

	@Override
	@Async
	@TransactionalEventListener
	public void orderStatusChanged(OrderStatusChanged event) {
		if (event.status() != OrderStatus.SHIPPED && event.status() != OrderStatus.DELIVERED) {
			return;
		}
		Order order = orders.findById(event.orderId()).orElseThrow();
		String key = "order-" + event.status().name().toLowerCase(Locale.ROOT) + ":" + order.getId();
		recipient(order).ifPresent(to -> send("ORDER_" + event.status().name(), key,
				(event.status() == OrderStatus.SHIPPED) ? MailTemplates.orderShipped(store, to, order)
						: MailTemplates.orderDelivered(store, to, order)));
	}

	@Override
	@Async
	@TransactionalEventListener
	public void orderCancelled(OrderCancelled event) {
		Order order = orders.findById(event.orderId()).orElseThrow();
		recipient(order).ifPresent(to -> send("ORDER_CANCELLED", "order-cancelled:" + order.getId(),
				MailTemplates.orderCancelled(store, to, order)));
	}

	/** The account's address, or the guest's. */
	private Optional<String> recipient(Order order) {
		if (order.getUserId() == null) {
			return Optional.ofNullable(order.getGuestEmail());
		}
		return users.findById(order.getUserId()).map(User::getEmail);
	}

	private void send(String kind, String key, Mail mail) {
		Instant now = clock.instant();
		if (!sent.claim(kind, hash(mail.to()), mail.subject(), key, now, now.minus(STALE))) {
			return;
		}
		try {
			mailer.send(mail);
		}
		catch (RuntimeException ex) {
			// only the kind of failure: a server's message may quote the address
			sent.finish(key, MailStatus.FAILED, ex.getClass().getSimpleName(), clock.instant());
			meters.counter("store.mail.failed", "kind", kind).increment();
			log.warn("Mail {} not sent ({}); it will be tried again", kind, ex.getClass().getSimpleName());
			throw ex;
		}
		sent.finish(key, MailStatus.SENT, null, clock.instant());
	}

	static String hash(String email) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(email.strip().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
