package com.ecommerce.store.service.impl.notification;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import com.ecommerce.store.config.mail.MailSettings;
import com.ecommerce.store.config.mail.Mailer.Mail;
import com.ecommerce.store.config.mail.Mailer;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.enums.MailStatus;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.order.Order;
import com.ecommerce.store.repository.account.UserRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.repository.catalog.StockRepository;
import com.ecommerce.store.repository.engagement.SubscriberRepository;
import com.ecommerce.store.repository.notification.SentMailRepository;
import com.ecommerce.store.repository.order.OrderItemRepository;
import com.ecommerce.store.repository.order.OrderRepository;
import com.ecommerce.store.service.event.OrderCancelled;
import com.ecommerce.store.service.event.OrderPlaced;
import com.ecommerce.store.service.event.OrderStatusChanged;
import com.ecommerce.store.service.event.StaffCreated;
import com.ecommerce.store.service.event.StockLow;
import com.ecommerce.store.service.interfaces.notification.NotificationService;
import com.ecommerce.store.service.support.OrderNumbers;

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

	private final SubscriberRepository subscribers;

	private final ProductVariantRepository variants;

	private final ProductRepository products;

	private final StockRepository stock;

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
		if (MailTemplates.awaitingUpi(order)) {
			staffAlert("UPI_TO_CHECK", "upi-to-check:" + order.getId(), order, MailTemplates.upiToCheck(store, store.staffAlert(), order));
		}
	}

	/** A mail to the staff alert address, when there is one. */
	private void staffAlert(String kind, String key, Order order, Mail mail) {
		if (store.staffAlert() == null || store.staffAlert().isBlank()) {
			log.info("No STAFF_ALERT_EMAIL: {} for order {} not mailed", kind, order.getId());
			return;
		}
		send(kind, key, mail);
	}

	@Override
	@Async
	@TransactionalEventListener
	public void orderStatusChanged(OrderStatusChanged event) {
		if (event.status() == OrderStatus.PAID) {
			paymentReceived(orders.findById(event.orderId()).orElseThrow());
			return;
		}
		if (event.status() != OrderStatus.SHIPPED && event.status() != OrderStatus.DELIVERED) {
			return;
		}
		Order order = orders.findById(event.orderId()).orElseThrow();
		String key = "order-" + event.status().name().toLowerCase(Locale.ROOT) + ":" + order.getId();
		recipient(order).ifPresent(to -> send("ORDER_" + event.status().name(), key,
				(event.status() == OrderStatus.SHIPPED) ? MailTemplates.orderShipped(store, to, order)
						: MailTemplates.orderDelivered(store, to, order)));
	}

	/** UPI only: cash changes hands at the door. Not when the order was cancelled before this ran. */
	private void paymentReceived(Order order) {
		if (order.getPaymentMethod() != PaymentMethod.UPI || order.getPaymentStatus() != PaymentStatus.COMPLETED) {
			return;
		}
		recipient(order).ifPresent(to -> send("PAYMENT_RECEIVED", "payment-received:" + order.getId(),
				MailTemplates.paymentReceived(store, to, order)));
	}

	@Override
	@Async
	@TransactionalEventListener
	public void orderCancelled(OrderCancelled event) {
		Order order = orders.findById(event.orderId()).orElseThrow();
		recipient(order).ifPresent(to -> send("ORDER_CANCELLED", "order-cancelled:" + order.getId(),
				MailTemplates.orderCancelled(store, to, order)));
		if (MailTemplates.upiRefundDue(order)) {
			staffAlert("UPI_TO_REFUND", "upi-to-refund:" + order.getId(), order, MailTemplates.upiToRefund(store, store.staffAlert(), order));
		}
	}

	@Override
	@Async
	@TransactionalEventListener
	public void staffCreated(StaffCreated event) {
		users.findById(event.userId())
			.ifPresent(user -> send("STAFF_CREATED", "staff-created:" + user.getId(),
					MailTemplates.staffCreated(store, user.getEmail(), user.getFirstName())));
	}

	@Override
	@Async
	@TransactionalEventListener
	public void stockLow(StockLow event) {
		if (store.staffAlert() == null || store.staffAlert().isBlank()) {
			log.info("No STAFF_ALERT_EMAIL: low stock of variant {} not mailed", event.variantId());
			return;
		}
		variants.findById(event.variantId()).filter(variant -> variant.getRestockLevel() != null).ifPresent(variant -> {
			int left = stock.findLevels(List.of(variant.getId())).getOrDefault(variant.getId(), 0);
			String product = products.findById(variant.getProductId()).map(found -> found.getName()).orElse(variant.getSku());
			LocalDate day = LocalDate.ofInstant(clock.instant(), OrderNumbers.SHOP_ZONE);
			send("STOCK_LOW", "stock-low:" + variant.getId() + ":" + day,
					MailTemplates.stockLow(store, store.staffAlert(), variant.getSku(), product, left, variant.getRestockLevel()));
		});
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
