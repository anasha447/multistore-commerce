package com.ecommerce.store.service.impl.order;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.StoreProperties;
import com.ecommerce.store.config.payment.PaymentProvider;
import com.ecommerce.store.dto.request.order.UpdateOrderStatusRequest;
import com.ecommerce.store.dto.request.order.UpdateShippingRequest;
import com.ecommerce.store.dto.response.order.OrderResponse;
import com.ecommerce.store.dto.response.order.OrderStatusHistoryResponse;
import com.ecommerce.store.dto.response.order.OrderSummaryResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.enums.ShippingStatus;
import com.ecommerce.store.model.order.Order;
import com.ecommerce.store.model.order.OrderItem;
import com.ecommerce.store.model.order.OrderStatusHistory;
import com.ecommerce.store.repository.account.UserRepository;
import com.ecommerce.store.repository.order.OrderHistoryRepository;
import com.ecommerce.store.repository.order.OrderItemRepository;
import com.ecommerce.store.repository.order.OrderRepository;
import com.ecommerce.store.security.request.Caller;
import com.ecommerce.store.service.event.OrderCancelled;
import com.ecommerce.store.service.event.OrderPlaced;
import com.ecommerce.store.service.event.OrderStatusChanged;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.catalog.InventoryService;
import com.ecommerce.store.service.interfaces.order.OrderService;
import com.ecommerce.store.service.interfaces.order.PaymentService;
import com.ecommerce.store.service.interfaces.promotion.CouponService;
import com.ecommerce.store.service.support.NewOrder;
import com.ecommerce.store.service.support.OrderNumbers;
import com.ecommerce.store.service.support.Paging;
import com.ecommerce.store.service.support.Pricing;

@Slf4j
@Service
@RequiredArgsConstructor
class OrderServiceImpl implements OrderService {

	private static final int NUMBER_TRIES = 5;

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

	private static final String[] SORTS = { "createdAt", "total", "status" };

	/** The history note of an order let go by the hold job. */
	static final String UNPAID = "Not paid in time";

	private final OrderRepository orders;

	private final OrderItemRepository items;

	/** Read only: the account behind an order, for its name and email. */
	private final UserRepository users;

	private final JsonMapper json;

	private final OrderHistoryRepository history;

	private final PaymentService payments;

	private final InventoryService inventory;

	private final CouponService coupons;

	private final AuditService audit;

	private final StoreProperties store;

	private final Caller caller;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	@Override
	@Transactional(readOnly = true)
	public String newNumber() {
		for (int i = 0; i < NUMBER_TRIES; i++) {
			String number = OrderNumbers.next(store.id(), clock.instant());
			if (!orders.existsByOrderNumber(number)) {
				return number;
			}
		}
		throw new IllegalStateException("No free order number after " + NUMBER_TRIES + " tries");
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public OrderResponse place(NewOrder placed) {
		Instant now = clock.instant();
		Order order = new Order();
		order.setOrderNumber(placed.orderNumber());
		order.setUserId(placed.userId());
		order.setGuestEmail(placed.guestEmail());
		order.setSubtotal(placed.subtotal());
		order.setDiscountAmount(placed.discountAmount());
		order.setTotal(placed.total());
		order.setCouponCode(placed.couponCode());
		order.setShippingAddress(placed.shippingAddress());
		order.setShippingState(placed.shippingState());
		order.setPaymentMethod(placed.paymentMethod());
		order.setShippingMethod(placed.shippingMethod());
		order.setShippingStatus(ShippingStatus.PENDING);
		order.setStatus(OrderStatus.PENDING);
		order.setPaymentStatus(PaymentStatus.PENDING);
		order.setCreatedAt(now);
		order.setUpdatedAt(now);
		orders.save(order);

		// the attempt row follows the order row in the same flush, and the provider decides how the order starts
		PaymentProvider.Started started = payments.start(order.getId(), placed.orderNumber(), placed.paymentMethod(), placed.total());
		order.setStatus(started.orderStatus());
		order.setPaymentStatus(started.paymentStatus());
		order.setTransactionId(started.transactionId());
		if (started.hold() != null) {
			order.setHoldExpiresAt(now.plus(started.hold()));
		}

		List<OrderItem> lines = new ArrayList<>();
		for (Pricing.QuotedLine line : placed.lines()) {
			OrderItem item = new OrderItem();
			item.setOrderId(order.getId());
			item.setLineNo(lines.size() + 1);
			item.setVariantId(line.variantId());
			item.setProductName(line.productName());
			item.setSku(line.sku());
			item.setUnitPrice(line.unitPrice());
			item.setQuantity(line.quantity());
			lines.add(item);
		}
		items.saveAll(lines);
		record(order, null, order.getStatus(), null, now);
		orders.flush();
		events.publishEvent(new OrderPlaced(order.getId()));
		return answer(order, lines);
	}

	@Override
	@Transactional(readOnly = true)
	public Page<OrderSummaryResponse> mine(Long userId, Pageable pageable) {
		return orders.findByUserId(userId, Paging.sorted(pageable, NEWEST_FIRST, SORTS)).map(OrderSummaryResponse::from);
	}

	@Override
	@Transactional(readOnly = true)
	public Page<OrderSummaryResponse> all(Pageable pageable) {
		return orders.findAll(Paging.sorted(pageable, NEWEST_FIRST, SORTS)).map(OrderSummaryResponse::from);
	}

	@Override
	@Transactional(readOnly = true)
	public OrderResponse get(Long userId, Long orderId) {
		Order order = visible(userId, orders.findById(orderId).orElse(null));
		return answer(order, items.findByOrderIdOrderByLineNo(order.getId()));
	}

	@Override
	@Transactional(readOnly = true)
	public OrderResponse byNumber(Long userId, String orderNumber) {
		Order order = visible(userId, orders.findByOrderNumber(orderNumber).orElse(null));
		return answer(order, items.findByOrderIdOrderByLineNo(order.getId()));
	}

	@Override
	@Transactional(readOnly = true)
	public List<OrderStatusHistoryResponse> history(Long userId, Long orderId) {
		Order order = visible(userId, orders.findById(orderId).orElse(null));
		return history.findByOrderIdOrderByChangedAt(order.getId()).stream().map(OrderStatusHistoryResponse::from).toList();
	}

	@Override
	@Transactional
	public OrderResponse cancel(Long userId, Long orderId) {
		Order order = visible(userId, orders.findById(orderId).orElse(null));
		return cancel(order, null);
	}

	@Override
	@Transactional
	public OrderResponse changeStatus(Long orderId, UpdateOrderStatusRequest request) {
		Order order = orders.findById(orderId).orElseThrow(OrderServiceImpl::notFound);
		if (request.status() == OrderStatus.CANCELLED) {
			return cancel(order, request.note());
		}
		OrderResponse before = response(order);
		OrderStatus from = order.getStatus();
		if (!from.canMoveTo(request.status())) {
			throw ApiException.badRequest("Illegal status transition");
		}
		switch (request.status()) {
			case PAID -> {
				if (order.getPaymentStatus() == PaymentStatus.PENDING) {
					order.setPaymentStatus(PaymentStatus.COMPLETED);
					payments.complete(order.getId());
				}
			}
			case SHIPPED -> order.setShippingStatus(ShippingStatus.SHIPPED);
			case DELIVERED -> order.setShippingStatus(ShippingStatus.DELIVERED);
			default -> throw new IllegalStateException("No move to " + request.status());
		}
		OrderResponse after = move(order, from, request.status(), request.note(), before, "ORDER_STATUS_CHANGED");
		events.publishEvent(new OrderStatusChanged(order.getId(), request.status()));
		return after;
	}

	@Override
	@Transactional
	public OrderResponse changeShipping(Long orderId, UpdateShippingRequest request) {
		Order order = orders.findById(orderId).orElseThrow(OrderServiceImpl::notFound);
		OrderResponse before = response(order);
		order.setShippingMethod(request.shippingMethod().strip());
		order.setTrackingNumber((request.trackingNumber() == null || request.trackingNumber().isBlank()) ? null
				: request.trackingNumber().strip());
		order.setUpdatedAt(clock.instant());
		orders.flush();
		OrderResponse after = response(order);
		audit.record("ORDER_SHIPPING_CHANGED", "order", order.getId(), before, after);
		return after;
	}

	@Override
	@Transactional(readOnly = true)
	public List<Long> pastHold(int max) {
		return orders.findPastHold(clock.instant(), Limit.of(max));
	}

	@Override
	@Transactional
	public boolean letGo(Long orderId) {
		Order order = orders.findById(orderId).orElse(null);
		if (order == null || order.getStatus() != OrderStatus.PENDING || order.getHoldExpiresAt() == null
				|| !order.getHoldExpiresAt().isBefore(clock.instant())) {
			return false;
		}
		cancel(order, UNPAID);
		return true;
	}

	/** Lock order as in checkout: variants (putBack), coupon (giveBack), then the order itself. */
	private OrderResponse cancel(Order order, String note) {
		if (order.getStatus() == OrderStatus.CANCELLED) {
			throw ApiException.conflict("Order is already cancelled");
		}
		if (!order.getStatus().canMoveTo(OrderStatus.CANCELLED)) {
			throw ApiException.conflict("Order cannot be cancelled after it has shipped");
		}
		OrderResponse before = response(order);
		Map<Long, Integer> quantities = new LinkedHashMap<>();
		before.items().forEach(item -> quantities.merge(item.productVariantId(), item.quantity(), Integer::sum));
		inventory.putBack(order.getOrderNumber(), quantities);
		coupons.giveBack(order.getOrderNumber());
		if (order.getPaymentStatus() == PaymentStatus.COMPLETED) {
			order.setPaymentStatus(PaymentStatus.REFUNDED);
			payments.refund(order.getId());
		}
		OrderResponse after = move(order, order.getStatus(), OrderStatus.CANCELLED, note, before, "ORDER_CANCELLED");
		events.publishEvent(new OrderCancelled(order.getId()));
		return after;
	}

	/** Saves the move with its history row; staff moves are audited too. A simultaneous edit fails on the version. */
	private OrderResponse move(Order order, OrderStatus from, OrderStatus to, String note, OrderResponse before, String action) {
		Instant now = clock.instant();
		order.setStatus(to);
		order.setUpdatedAt(now);
		record(order, from, to, note, now);
		orders.flush();
		OrderResponse after = response(order);
		if (caller.isStaff()) {
			audit.record(action, "order", order.getId(), before, after);
		}
		return after;
	}

	private OrderResponse response(Order order) {
		return answer(order, items.findByOrderIdOrderByLineNo(order.getId()));
	}

	/** An id or a number is never proof: only the owner and staff see an order. */
	private Order visible(Long userId, Order order) {
		if (order == null || !(caller.isStaff() || userId.equals(order.getUserId()))) {
			throw notFound();
		}
		return order;
	}

	private static ApiException notFound() {
		return ApiException.notFound("Order not found.");
	}

	@Override
	@Transactional(readOnly = true)
	public OrderResponse track(String orderNumber, String email) {
		return response(tracked(orderNumber, email)).forTracking();
	}

	@Override
	@Transactional
	public OrderResponse cancelTracked(String orderNumber, String email) {
		return cancel(tracked(orderNumber, email), null).forTracking();
	}

	/** The number and the email it was placed with (a guest's, or the account's) together are the proof. */
	private Order tracked(String orderNumber, String email) {
		return orders.findTracked(orderNumber.strip(), User.normaliseEmail(email))
			.orElseThrow(OrderServiceImpl::notFound);
	}

	@Override
	@Transactional(readOnly = true)
	public OrderResponse load(Long orderId) {
		Order order = orders.findById(orderId).orElseThrow();
		return answer(order, items.findByOrderIdOrderByLineNo(orderId));
	}

	private void record(Order order, OrderStatus from, OrderStatus to, String note, Instant at) {
		OrderStatusHistory move = new OrderStatusHistory();
		move.setOrderId(order.getId());
		move.setFromStatus(from);
		move.setToStatus(to);
		move.setNote(note);
		move.setChangedBy(caller.id().orElse(null));
		move.setChangedAt(at);
		history.save(move);
	}

	/** The order's answer with who placed it: the account, or the guest's recipient name and email. */
	private OrderResponse answer(Order order, List<OrderItem> lines) {
		if (order.getUserId() != null) {
			return users.findById(order.getUserId())
				.map(u -> OrderResponse.from(order, lines, fullName(u.getFirstName(), u.getLastName()), u.getEmail()))
				.orElseGet(() -> OrderResponse.from(order, lines, null, null));
		}
		return OrderResponse.from(order, lines, recipient(order.getShippingAddress()), order.getGuestEmail());
	}

	private static String fullName(String first, String last) {
		String name = ((first == null ? "" : first) + " " + (last == null ? "" : last)).strip();
		return name.isEmpty() ? null : name;
	}

	/** The recipient's name from the address snapshot; null when the snapshot cannot be read. */
	private String recipient(String snapshot) {
		if (snapshot == null) {
			return null;
		}
		try {
			String name = json.readTree(snapshot).path("recipientName").asString(null);
			return name == null || name.isBlank() ? null : name;
		}
		catch (RuntimeException ex) {
			log.warn("Unreadable address snapshot on an order");
			return null;
		}
	}

}
