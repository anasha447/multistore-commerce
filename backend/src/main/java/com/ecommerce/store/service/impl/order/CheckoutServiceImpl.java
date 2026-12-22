package com.ecommerce.store.service.impl.order;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.sql.SQLException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import com.ecommerce.store.dto.request.order.CheckoutRequest;
import com.ecommerce.store.dto.request.order.GuestCheckoutRequest;
import com.ecommerce.store.dto.request.order.ShippingAddressRequest;
import com.ecommerce.store.dto.response.order.OrderResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.repository.order.IdempotencyRepository;
import com.ecommerce.store.repository.order.OrderRepository;
import com.ecommerce.store.security.token.Hashes;
import com.ecommerce.store.service.interfaces.cart.CartService;
import com.ecommerce.store.service.interfaces.cart.PricingService;
import com.ecommerce.store.service.interfaces.catalog.InventoryService;
import com.ecommerce.store.service.interfaces.order.CheckoutService;
import com.ecommerce.store.service.interfaces.order.OrderService;
import com.ecommerce.store.service.interfaces.order.PaymentService;
import com.ecommerce.store.service.interfaces.promotion.CouponService;
import com.ecommerce.store.service.support.NewOrder;
import com.ecommerce.store.service.support.Pricing;

@Slf4j
@Service
@RequiredArgsConstructor
class CheckoutServiceImpl implements CheckoutService {

	static final String REQUEST_IN_PROGRESS = "REQUEST_IN_PROGRESS";

	static final String KEY_REUSED = "IDEMPOTENCY_KEY_REUSED";

	private static final int KEY_LENGTH = 80;

	private static final Duration KEY_LIFETIME = Duration.ofHours(24);

	private static final BigDecimal NOTHING = new BigDecimal("0.00");

	private final CartService carts;

	private final PricingService pricing;

	private final InventoryService inventory;

	private final CouponService coupons;

	private final OrderService orders;

	private final PaymentService payments;

	private final OrderRepository orderRows;

	private final IdempotencyRepository keys;

	private final TransactionTemplate transaction;

	private final JsonMapper json;

	private final Clock clock;

	@Override
	public OrderResponse checkout(Long userId, CheckoutRequest request, String key) {
		Purchase purchase = new Purchase(new Buyer(userId, null), request.shippingAddress(), request.paymentMethod(),
				blankToNull(request.couponCode()), blankToNull(request.shippingMethod()));
		return run(key, purchase, () -> carts.checkoutLines(userId), () -> carts.clear(userId));
	}

	@Override
	public OrderResponse guestCheckout(GuestCheckoutRequest request, String key) {
		Purchase purchase = new Purchase(new Buyer(null, User.normaliseEmail(request.guestEmail())), request.shippingAddress(),
				request.paymentMethod(), blankToNull(request.couponCode()), blankToNull(request.shippingMethod()));
		List<Pricing.Line> lines = request.items().stream().map(item -> new Pricing.Line(item.productVariantId(), item.quantity())).toList();
		return run(key, purchase, () -> lines, () -> {
		});
	}

	/** Runs where jobs are on (Jobs enables scheduling). */
	@Override
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
	public int forgetOldKeys() {
		return keys.deleteOlderThan(clock.instant().minus(KEY_LIFETIME));
	}

	/**
	 * One transaction. A failure after the work is done can only come from the commit, whose result is then
	 * unknown: the order may exist. The storefront keeps the key for that answer only, so it must be 409
	 * REQUEST_IN_PROGRESS and never 5xx.
	 */
	private OrderResponse run(String key, Purchase purchase, Supplier<List<Pricing.Line>> basket, Runnable after) {
		if (key != null && (key.isBlank() || key.length() > KEY_LENGTH)) {
			throw ApiException.badRequest("Idempotency-Key must be 1 to " + KEY_LENGTH + " characters");
		}
		payments.checkOffered(purchase.method());
		AtomicBoolean done = new AtomicBoolean();
		try {
			return transaction.execute(status -> {
				orderRows.limitLockWaits();
				OrderResponse answer = place(key, purchase, basket, after);
				done.set(true);
				return answer;
			});
		}
		catch (ApiException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			if (!done.get()) {
				if (lockTimeout(ex)) {
					// stock or a coupon held by other checkouts for longer than the lock timeout
					throw ApiException.conflict("The shop is busy right now. Please try again.");
				}
				throw ex;
			}
			log.warn("Checkout commit result unknown", ex);
			throw inProgress();
		}
	}

	private OrderResponse place(String key, Purchase purchase, Supplier<List<Pricing.Line>> basket, Runnable after) {
		String requester = purchase.buyer().key();
		if (key != null) {
			IdempotencyRepository.Claim earlier = keys.find(key).orElse(null);
			if (earlier != null) {
				return replay(earlier, requester, purchase);
			}
		}
		List<Pricing.Line> lines = Pricing.merge(basket.get());
		if (lines.isEmpty()) {
			throw ApiException.badRequest("Cart is empty");
		}
		if (key != null && !claim(key, requester, hash(lines, purchase))) {
			// finished by a request that committed while this one looked
			return replay(keys.find(key).orElseThrow(), requester, purchase);
		}
		OrderResponse placed = place(lines, purchase);
		if (key != null) {
			keys.attach(key, placed.id());
		}
		after.run();
		return placed;
	}

	/** The steps after the key, in the documented lock order: variants by ascending id, coupon, then the order. */
	private OrderResponse place(List<Pricing.Line> lines, Purchase purchase) {
		Pricing.Quote quote = pricing.quote(lines);
		// a guest basket may hold a variant that no longer exists or cannot be sold
		quote.lines().stream().filter(line -> !line.available()).findFirst().ifPresent(line -> {
			throw ApiException.conflict("Variant is not available: " + line.variantId());
		});
		String number = orders.newNumber();
		Map<Long, Integer> quantities = new LinkedHashMap<>();
		quote.lines().forEach(line -> quantities.put(line.variantId(), line.quantity()));
		inventory.take(number, quantities);

		String code = purchase.couponCode();
		BigDecimal couponAmount = (code == null) ? NOTHING : coupons.claim(code, purchase.buyer().key(), number, quote.subtotal());
		BigDecimal total = Pricing.total(quote.subtotal(), couponAmount);
		ShippingAddressRequest address = purchase.address();
		return orders.place(new NewOrder(number, purchase.buyer().userId(), purchase.buyer().guestEmail(), quote.lines(),
				quote.subtotal(), couponAmount, total, code, json.writeValueAsString(address), blankToNull(address.state()),
				purchase.method(), purchase.shippingMethod()));
	}

	private boolean claim(String key, String requester, String hash) {
		try {
			return keys.claim(key, requester, hash, clock.instant());
		}
		catch (RuntimeException ex) {
			if (lockTimeout(ex)) {
				// another request with this key holds it and has not finished within the lock timeout
				throw inProgress();
			}
			throw ex;
		}
	}

	/** Postgres gave up waiting for a lock (SQL state 55P03, lock_not_available). */
	private static boolean lockTimeout(Throwable error) {
		for (Throwable cause = error; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql && "55P03".equals(sql.getSQLState())) {
				return true;
			}
		}
		return false;
	}

	/** The key was used: the same request gets that order again; anything else is refused. */
	private OrderResponse replay(IdempotencyRepository.Claim earlier, String requester, Purchase purchase) {
		if (!earlier.requester().equals(requester)) {
			throw ApiException.conflict("Conflict");
		}
		if (earlier.orderId() == null) {
			throw inProgress();
		}
		OrderResponse order = orders.load(earlier.orderId());
		// a signed-in retry arrives with the cart already empty: the lines are the order's own
		List<Pricing.Line> lines = order.items().stream().map(item -> new Pricing.Line(item.productVariantId(), item.quantity())).toList();
		if (!hash(lines, purchase).equals(earlier.requestHash())) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "This key was used for a different checkout", KEY_REUSED);
		}
		return order;
	}

	/** SHA-256 over the merged lines, address, payment method, coupon and shipping method. */
	private String hash(List<Pricing.Line> lines, Purchase purchase) {
		String basket = lines.stream()
			.sorted(Comparator.comparing(Pricing.Line::variantId))
			.map(line -> line.variantId() + "x" + line.quantity())
			.collect(Collectors.joining(","));
		return Hashes.sha256(String.join("\n", basket, json.writeValueAsString(purchase.address()), purchase.method().name(),
				String.valueOf(purchase.couponCode()), String.valueOf(purchase.shippingMethod())));
	}

	private static ApiException inProgress() {
		return new ApiException(HttpStatus.CONFLICT, "This order is still being placed. Check your orders.", REQUEST_IN_PROGRESS);
	}

	private static String blankToNull(String text) {
		return (text == null || text.isBlank()) ? null : text.strip();
	}

	/** What is bought, by whom, and how it is paid and sent. */
	private record Purchase(Buyer buyer, ShippingAddressRequest address, PaymentMethod method, String couponCode,
			String shippingMethod) {
	}

	/** A signed-in customer or a guest, and the key coupon limits and idempotency keys use. */
	private record Buyer(Long userId, String guestEmail) {

		String key() {
			return (userId != null) ? "u:" + userId : "e:" + guestEmail;
		}

	}

}
