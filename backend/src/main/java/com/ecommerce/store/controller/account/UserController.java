package com.ecommerce.store.controller.account;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.store.dto.request.account.ChangePasswordRequest;
import com.ecommerce.store.dto.request.account.UpdateProfileRequest;
import com.ecommerce.store.dto.response.account.UserResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.security.request.CurrentUserId;
import com.ecommerce.store.service.interfaces.account.AuthService;
import com.ecommerce.store.service.interfaces.account.UserService;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
class UserController {

	private final UserService userService;

	private final AuthService authService;

	@GetMapping
	UserResponse me(@CurrentUserId Long userId) {
		return userService.me(userId);
	}

	@PutMapping
	UserResponse update(@CurrentUserId Long userId, @Valid @RequestBody UpdateProfileRequest request) {
		return userService.update(userId, request);
	}

	@PutMapping("/password")
	@RateLimited(RateLimitRule.PASSWORD)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void changePassword(@CurrentUserId Long userId, @Valid @RequestBody ChangePasswordRequest request) {
		authService.changePassword(userId, request);
	}

}
