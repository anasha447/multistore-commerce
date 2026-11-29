package com.ecommerce.store.service.impl;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import com.ecommerce.store.dto.request.CheckoutRequest;
import com.ecommerce.store.dto.request.ShippingAddressRequest;
import com.ecommerce.store.dto.response.OrderResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.repository.OrderRepository;
import com.ecommerce.store.service.NewOrder;
import com.ecommerce.store.service.Pricing;
import com.ecommerce.store.service.interfaces.CartService;
import com.ecommerce.store.service.interfaces.CheckoutService;
import com.ecommerce.store.service.interfaces.CouponService;
import com.ecommerce.store.service.interfaces.InventoryService;
import com.ecommerce.store.service.interfaces.OrderService;
import com.ecommerce.store.service.interfaces.PaymentService;
import com.ecommerce.store.service.interfaces.PricingService;

@Service
@RequiredArgsConstructor
class CheckoutServiceImpl implements CheckoutService {

	private static final BigDecimal NOTHING = new BigDecimal("0.00");

	private final CartService carts;

	private final PricingService pricing;

	private final InventoryService inventory;

	private final CouponService coupons;

	private final OrderService orders;

	private final PaymentService payments;

	private final OrderRepository orderRows;

	private final TransactionTemplate transaction;

	private final JsonMapper json;

	@Override
	public OrderResponse checkout(Long userId, CheckoutRequest request) {
		payments.checkOffered(request.paymentMethod());
		return transaction.execute(status -> {
			orderRows.limitLockWaits();
			List<Pricing.Line> lines = carts.checkoutLines(userId);
			if (lines.isEmpty()) {
				throw ApiException.badRequest("Cart is empty");
			}
			OrderResponse placed = place(lines, new Buyer(userId, null), request.shippingAddress(), request.paymentMethod(),
					request.couponCode(), request.shippingMethod());
			carts.clear(userId);
			return placed;
		});
	}

	/** The steps after the key, in the documented lock order: variants by ascending id, coupon, then the order. */
	private OrderResponse place(List<Pricing.Line> lines, Buyer buyer, ShippingAddressRequest address, PaymentMethod method,
			String couponCode, String shippingMethod) {
		Pricing.Quote quote = pricing.quote(lines);
		quote.lines().stream().filter(line -> !line.available()).findFirst().ifPresent(line -> {
			throw ApiException.conflict("Variant is not available: " + line.variantId());
		});
		String number = orders.newNumber();
		Map<Long, Integer> quantities = new LinkedHashMap<>();
		quote.lines().forEach(line -> quantities.put(line.variantId(), line.quantity()));
		inventory.take(number, quantities);

		String code = (couponCode == null || couponCode.isBlank()) ? null : couponCode.strip();
		BigDecimal couponAmount = (code == null) ? NOTHING : coupons.claim(code, buyer.key(), number, quote.subtotal());
		BigDecimal total = Pricing.total(quote.subtotal(), couponAmount);
		return orders.place(new NewOrder(number, buyer.userId(), buyer.guestEmail(), quote.lines(), quote.subtotal(),
				couponAmount, total, code, json.writeValueAsString(address), blankToNull(address.state()), method,
				blankToNull(shippingMethod)));
	}

	private static String blankToNull(String text) {
		return (text == null || text.isBlank()) ? null : text.strip();
	}

	/** A signed-in customer or a guest, and the key their coupon uses are counted by. */
	private record Buyer(Long userId, String guestEmail) {

		String key() {
			return (userId != null) ? "u:" + userId : "e:" + guestEmail;
		}

	}

}
