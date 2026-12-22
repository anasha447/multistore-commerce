package com.ecommerce.store.controller.order;

import java.util.List;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.order.CheckoutRequest;
import com.ecommerce.store.dto.request.order.GuestCheckoutRequest;
import com.ecommerce.store.dto.request.order.TrackCancelRequest;
import com.ecommerce.store.dto.request.order.UpdateOrderStatusRequest;
import com.ecommerce.store.dto.request.order.UpdateShippingRequest;
import com.ecommerce.store.dto.response.order.OrderResponse;
import com.ecommerce.store.dto.response.order.OrderStatusHistoryResponse;
import com.ecommerce.store.dto.response.order.OrderSummaryResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.security.request.CurrentUserId;
import com.ecommerce.store.service.interfaces.order.CheckoutService;
import com.ecommerce.store.service.interfaces.order.OrderService;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
class OrderController {

	/** One per checkout visit, sent by the storefront (STOREFRONT-INTEGRATION section 5). */
	static final String IDEMPOTENCY_KEY = "Idempotency-Key";

	private final CheckoutService checkoutService;

	private final OrderService orderService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RateLimited(RateLimitRule.CHECKOUT)
	OrderResponse checkout(@CurrentUserId Long userId, @Valid @RequestBody CheckoutRequest request,
			@RequestHeader(name = IDEMPOTENCY_KEY, required = false) String key) {
		return checkoutService.checkout(userId, request, key);
	}

	@PostMapping("/guest")
	@ResponseStatus(HttpStatus.CREATED)
	@RateLimited(RateLimitRule.CHECKOUT)
	OrderResponse guestCheckout(@Valid @RequestBody GuestCheckoutRequest request,
			@RequestHeader(name = IDEMPOTENCY_KEY, required = false) String key) {
		return checkoutService.guestCheckout(request, key);
	}

	@GetMapping
	Page<OrderSummaryResponse> mine(@CurrentUserId Long userId, Pageable pageable) {
		return orderService.mine(userId, pageable);
	}

	@GetMapping("/admin")
	Page<OrderSummaryResponse> all(Pageable pageable) {
		return orderService.all(pageable);
	}

	@GetMapping("/{id}")
	OrderResponse get(@CurrentUserId Long userId, @PathVariable Long id) {
		return orderService.get(userId, id);
	}

	@GetMapping("/by-number/{orderNumber}")
	OrderResponse byNumber(@CurrentUserId Long userId, @PathVariable String orderNumber) {
		return orderService.byNumber(userId, orderNumber);
	}

	@GetMapping("/{id}/history")
	List<OrderStatusHistoryResponse> history(@CurrentUserId Long userId, @PathVariable Long id) {
		return orderService.history(userId, id);
	}

	@PostMapping("/{id}/cancel")
	OrderResponse cancel(@CurrentUserId Long userId, @PathVariable Long id) {
		return orderService.cancel(userId, id);
	}

	@PutMapping("/{id}/status")
	OrderResponse changeStatus(@PathVariable Long id, @Valid @RequestBody UpdateOrderStatusRequest request) {
		return orderService.changeStatus(id, request);
	}

	@PutMapping("/{id}/shipping")
	OrderResponse changeShipping(@PathVariable Long id, @Valid @RequestBody UpdateShippingRequest request) {
		return orderService.changeShipping(id, request);
	}

	/** Guests only: the number and the email together. */
	@GetMapping("/track")
	@RateLimited(RateLimitRule.TRACK)
	OrderResponse track(@RequestParam String number, @RequestParam String email) {
		return orderService.track(number, email);
	}

	/** Guests only: the same number and email as tracking, before the order ships. */
	@PostMapping("/track/cancel")
	@RateLimited(RateLimitRule.TRACK)
	OrderResponse cancelTracked(@Valid @RequestBody TrackCancelRequest request) {
		return orderService.cancelTracked(request.number(), request.email());
	}

}
