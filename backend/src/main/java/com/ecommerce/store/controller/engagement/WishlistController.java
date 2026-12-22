package com.ecommerce.store.controller.engagement;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.engagement.WishlistItemRequest;
import com.ecommerce.store.dto.response.engagement.WishlistItemResponse;
import com.ecommerce.store.dto.response.engagement.WishlistResponse;
import com.ecommerce.store.security.request.CurrentUserId;
import com.ecommerce.store.service.interfaces.engagement.WishlistService;

@RestController
@RequestMapping("/api/wishlist")
@RequiredArgsConstructor
class WishlistController {

	private final WishlistService wishlistService;

	@GetMapping
	WishlistResponse get(@CurrentUserId Long userId) {
		return wishlistService.get(userId);
	}

	@PostMapping("/items")
	@ResponseStatus(HttpStatus.CREATED)
	WishlistItemResponse add(@CurrentUserId Long userId, @Valid @RequestBody WishlistItemRequest request) {
		return wishlistService.add(userId, request);
	}

	@DeleteMapping("/items/{itemId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void remove(@CurrentUserId Long userId, @PathVariable Long itemId) {
		wishlistService.remove(userId, itemId);
	}

}
