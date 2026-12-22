package com.ecommerce.store.service.impl.fulfilment;

import com.ecommerce.store.config.fulfilment.Qikink;
import com.ecommerce.store.dto.request.order.ShippingAddressRequest;
import com.ecommerce.store.dto.request.order.UpdateOrderStatusRequest;
import com.ecommerce.store.dto.request.order.UpdateShippingRequest;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.enums.FulfilmentStatus;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.order.Order;
import com.ecommerce.store.model.order.OrderItem;
import com.ecommerce.store.repository.account.UserRepository;
import com.ecommerce.store.repository.fulfilment.FulfilmentRepository;
import com.ecommerce.store.repository.fulfilment.FulfilmentSkuRepository;
import com.ecommerce.store.repository.order.OrderItemRepository;
import com.ecommerce.store.repository.order.OrderRepository;
import com.ecommerce.store.service.event.OrderCancelled;
import com.ecommerce.store.service.event.OrderPlaced;
import com.ecommerce.store.service.event.OrderStatusChanged;
import com.ecommerce.store.service.interfaces.fulfilment.FulfilmentService;
import com.ecommerce.store.service.interfaces.order.OrderService;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Like the order mails: after commit, from the stored event, outside any transaction. The row in
 * {@code fulfilments} is claimed before Qikink is called, so a second delivery sends nothing; a failure on the way
 * throws, the event stays open and is delivered again. Qikink's refusals are held for staff, never retried blindly.
 * Order moves go through {@link OrderService}, so history, audit, mails and caches work as for a staff move.
 */
@Service
@ConditionalOnBooleanProperty("store.qikink.enabled")
@RequiredArgsConstructor
@Slf4j
class FulfilmentServiceImpl implements FulfilmentService {

	static final String PROVIDER = "QIKINK";

	/** A copy that took an order this long ago and never finished has died; another may send it. */
	private static final Duration STALE = Duration.ofMinutes(10);

	/** Qikink lists at most ten orders a page. */
	private static final int PAGE = 10;

	/** Sent orders checked in one run, one call each (Qikink allows 60 a minute); the longest unchecked first. */
	private static final int RUN = 50;

	private static final int ADDRESS_LINE = 90;

	/** The courier has it (Qikink's status names, compared in lower case). */
	static final Set<String> ON_THE_WAY = Set.of("picked up", "in-transit", "out for delivery", "delivery rescheduled",
			"not attempted", "consignee unavailable", "residence / office closed", "otp not shared", "misrouted", "oda",
			"self collect", "maximum attempts reached");

	/** Staff must look: nothing moves here on its own. */
	static final Set<String> PROBLEMS = Set.of("cancelled", "rto initiated", "returned", "partially returned", "lost",
			"refused to accept", "open delivery refused", "exception", "incorrect/incomplete address", "out of stock",
			"live-oos", "on hold", "archived", "reverse pickup initiated", "otp verification cancelled");

	private final OrderRepository orders;

	private final OrderItemRepository items;

	private final UserRepository users;

	private final FulfilmentRepository fulfilments;

	private final OrderService orderService;

	private final Qikink qikink;

	/** Which variants Qikink makes: read per order, so a link saved in the console counts at once (ADR-0024). */
	private final FulfilmentSkuRepository links;

	private final JsonMapper json;

	private final MeterRegistry meters;

	private final Clock clock;

	@Override
	@Async
	@TransactionalEventListener
	public void orderPlaced(OrderPlaced event) {
		send(event.orderId());
	}

	@Override
	@Async
	@TransactionalEventListener
	public void orderStatusChanged(OrderStatusChanged event) {
		if (event.status() == OrderStatus.PAID) {
			send(event.orderId());
		}
	}

	@Override
	@Async
	@TransactionalEventListener
	public void orderCancelled(OrderCancelled event) {
		Optional<FulfilmentStatus> status = fulfilments.status(event.orderId());
		if (status.isPresent() && (status.get() == FulfilmentStatus.SENT || status.get() == FulfilmentStatus.SENDING)) {
			hold(event.orderId(), "Cancelled in the store: cancel it in the Qikink dashboard too");
		}
	}

	@Override
	@Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT1M")
	public void followUp() {
		List<FulfilmentRepository.Sent> open = fulfilments.open(RUN);
		for (int from = 0; from < open.size(); from += PAGE) {
			List<FulfilmentRepository.Sent> page = open.subList(from, Math.min(from + PAGE, open.size()));
			Map<Long, Long> orderOf = page.stream()
				.collect(Collectors.toMap(FulfilmentRepository.Sent::externalId, FulfilmentRepository.Sent::orderId));
			List<Qikink.Status> found;
			try {
				found = qikink.statuses(orderOf.keySet());
			}
			catch (Qikink.Unavailable | Qikink.Rejected ex) {
				meters.counter("store.fulfilment.check.failed").increment();
				log.warn("Qikink status check failed ({}: {}); next run in ten minutes", ex.getClass().getSimpleName(), ex.getMessage());
				return;
			}
			for (Qikink.Status status : found) {
				Long orderId = orderOf.get(status.id());
				if (orderId != null) {
					follow(orderId, status);
				}
			}
		}
	}

	private void send(long orderId) {
		Order order = orders.findById(orderId).orElseThrow();
		if (order.getStatus() != OrderStatus.PAID) {
			return;
		}
		List<OrderItem> lines = items.findByOrderIdOrderByLineNo(orderId);
		Map<Long, FulfilmentSkuRepository.Link> made = links.findLinks(lines.stream().map(OrderItem::getVariantId)
			.filter(Objects::nonNull).collect(Collectors.toSet()));
		List<OrderItem> ours = lines.stream().filter(line -> made.containsKey(line.getVariantId())).toList();
		if (ours.isEmpty()) {
			return;
		}
		String reference = reference(order.getOrderNumber());
		if (!fulfilments.claim(orderId, PROVIDER, reference, clock.instant(), clock.instant().minus(STALE))) {
			return;
		}
		if (ours.size() != lines.size()) {
			hold(orderId, "Mixed order: " + lines.stream().filter(line -> !made.containsKey(line.getVariantId())).map(OrderItem::getSku)
				.collect(Collectors.joining(", ")) + " not made by Qikink; ship it yourself");
			return;
		}
		Optional<Qikink.Address> address = address(order);
		if (address.isEmpty()) {
			return;
		}
		Qikink.NewOrder request = new Qikink.NewOrder(reference, order.getPaymentMethod() == PaymentMethod.COD, order.getTotal(),
				lines.stream().map(line -> line(made.get(line.getVariantId()), line)).toList(),
				address.get());
		long externalId;
		try {
			externalId = qikink.create(request);
		}
		catch (Qikink.Rejected ex) {
			// perhaps an earlier try reached Qikink after all; if that cannot be told, Qikink's reason is what counts
			Optional<Long> there = lookUp(reference);
			if (there.isEmpty()) {
				hold(orderId, "Qikink refused it: " + ex.getMessage());
				return;
			}
			externalId = there.get();
		}
		catch (RuntimeException ex) {
			fulfilments.stop(orderId, FulfilmentStatus.FAILED, ex.getClass().getSimpleName() + ": " + ex.getMessage(), clock.instant());
			meters.counter("store.fulfilment.failed").increment();
			log.warn("Order {} not sent to Qikink ({}); it will be tried again", order.getOrderNumber(), ex.getClass().getSimpleName());
			throw ex;
		}
		fulfilments.sent(orderId, externalId, clock.instant());
		meters.counter("store.fulfilment.sent").increment();
		log.info("Order {} sent to Qikink as {}", order.getOrderNumber(), externalId);
	}

	private static Qikink.Line line(FulfilmentSkuRepository.Link link, OrderItem item) {
		return new Qikink.Line(link.externalSku(), item.getQuantity(), item.getUnitPrice(), link.plain());
	}

	private Optional<Long> lookUp(String reference) {
		try {
			return qikink.idOf(reference);
		}
		catch (RuntimeException ex) {
			log.warn("Qikink lookup of {} failed ({})", reference, ex.getClass().getSimpleName());
			return Optional.empty();
		}
	}

	private void follow(long orderId, Qikink.Status status) {
		String said = status.status().strip();
		String key = said.toLowerCase(Locale.ROOT);
		boolean delivered = key.equals("delivered");
		try {
			if (delivered || ON_THE_WAY.contains(key)) {
				if (!advance(orderId, delivered ? OrderStatus.DELIVERED : OrderStatus.SHIPPED, said, status)) {
					return;
				}
			}
			fulfilments.seen(orderId, said.isEmpty() ? "unknown" : said, delivered, clock.instant());
			if (PROBLEMS.contains(key)) {
				hold(orderId, "Qikink says: " + said);
			}
		}
		catch (RuntimeException ex) {
			meters.counter("store.fulfilment.check.failed").increment();
			log.warn("Order {} not moved from Qikink's \"{}\" ({}); tried again next run", orderId, said, ex.getClass().getSimpleName());
		}
	}

	/** Moves our order to SHIPPED (with courier and AWB) and on to DELIVERED. False when it was cancelled here. */
	private boolean advance(long orderId, OrderStatus target, String said, Qikink.Status status) {
		Order order = orders.findById(orderId).orElseThrow();
		if (order.getStatus() == OrderStatus.CANCELLED) {
			hold(orderId, "Cancelled in the store but Qikink says " + said + ": cancel it in the Qikink dashboard");
			return false;
		}
		OrderStatus now = order.getStatus();
		if (now == OrderStatus.PAID) {
			String method = (status.courier() == null) ? "Qikink" : cut("Qikink, " + status.courier(), 64);
			orderService.changeShipping(orderId, new UpdateShippingRequest(method, (status.awb() == null) ? null : cut(status.awb(), 100)));
			orderService.changeStatus(orderId, new UpdateOrderStatusRequest(OrderStatus.SHIPPED, "Qikink: " + said));
			now = OrderStatus.SHIPPED;
		}
		if (target == OrderStatus.DELIVERED && now == OrderStatus.SHIPPED) {
			orderService.changeStatus(orderId, new UpdateOrderStatusRequest(OrderStatus.DELIVERED, "Qikink: " + said));
		}
		return true;
	}

	/** Qikink's form of the address; empty, and the order held, when Qikink could not use it. */
	private Optional<Qikink.Address> address(Order order) {
		ShippingAddressRequest to = json.readValue(order.getShippingAddress(), ShippingAddressRequest.class);
		String email = (order.getUserId() == null) ? order.getGuestEmail()
				: users.findById(order.getUserId()).map(User::getEmail).orElse(null);
		String country = (to.country() == null) ? "" : to.country().strip();
		if (!country.equalsIgnoreCase("India") && !country.equalsIgnoreCase("IN")) {
			hold(order.getId(), "Qikink ships within India only");
			return Optional.empty();
		}
		if (blank(to.phone()) || blank(email) || blank(to.state())) {
			hold(order.getId(), "Qikink needs a phone, an email and a state");
			return Optional.empty();
		}
		String[] name = to.recipientName().strip().split("\\s+", 2);
		String[] lines = split(to.line1().strip(), blank(to.line2()) ? "" : to.line2().strip());
		return Optional.of(new Qikink.Address(name[0], (name.length > 1) ? name[1] : null, lines[0],
				lines[1].isEmpty() ? null : lines[1], to.phone().strip(),
				email, to.city().strip(), to.postalCode().strip(), to.state().strip(), "IN"));
	}

	/** Qikink's first line takes 90 characters; the rest goes before the second line. */
	static String[] split(String line1, String line2) {
		if (line1.length() <= ADDRESS_LINE) {
			return new String[] { line1, line2 };
		}
		int cut = line1.lastIndexOf(' ', ADDRESS_LINE);
		if (cut <= 0) {
			cut = ADDRESS_LINE;
		}
		String rest = line1.substring(cut).strip();
		return new String[] { line1.substring(0, cut).strip(), line2.isEmpty() ? rest : rest + ", " + line2 };
	}

	/** Our number in Qikink's alphabet: AD261206-39G97H is AD261206_39G97H. */
	static String reference(String orderNumber) {
		String reference = orderNumber.replaceAll("[^A-Za-z0-9_]", "_");
		return (reference.length() <= 15) ? reference : reference.substring(reference.length() - 15);
	}

	private void hold(long orderId, String why) {
		fulfilments.stop(orderId, FulfilmentStatus.HELD, why, clock.instant());
		meters.counter("store.fulfilment.held").increment();
		log.warn("Qikink order {} needs staff: {}", orderId, why);
	}

	private static boolean blank(String text) {
		return text == null || text.isBlank();
	}

	private static String cut(String text, int max) {
		return (text.length() <= max) ? text : text.substring(0, max);
	}

}
