package com.ecommerce.store.controller.cart;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.cart.CartItemRequest;
import com.ecommerce.store.dto.request.cart.CartPriceRequest;
import com.ecommerce.store.dto.request.cart.UpdateCartItemRequest;
import com.ecommerce.store.dto.response.cart.CartResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.security.request.CurrentUserId;
import com.ecommerce.store.service.interfaces.cart.CartService;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
class CartController {

	private final CartService cartService;

	@GetMapping
	CartResponse get(@CurrentUserId Long userId) {
		return cartService.get(userId);
	}

	/** Public: a guest basket from the browser. */
	@PostMapping("/price")
	@RateLimited(RateLimitRule.PRICE)
	CartResponse price(@Valid @RequestBody CartPriceRequest request) {
		return cartService.price(request);
	}

	@PostMapping("/items")
	@ResponseStatus(HttpStatus.CREATED)
	CartResponse add(@CurrentUserId Long userId, @Valid @RequestBody CartItemRequest request) {
		return cartService.add(userId, request);
	}

	@PutMapping("/items/{itemId}")
	CartResponse update(@CurrentUserId Long userId, @PathVariable Long itemId,
			@Valid @RequestBody UpdateCartItemRequest request) {
		return cartService.update(userId, itemId, request);
	}

	@DeleteMapping("/items/{itemId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void remove(@CurrentUserId Long userId, @PathVariable Long itemId) {
		cartService.remove(userId, itemId);
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void clear(@CurrentUserId Long userId) {
		cartService.clear(userId);
	}

}
