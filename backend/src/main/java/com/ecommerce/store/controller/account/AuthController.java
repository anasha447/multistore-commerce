package com.ecommerce.store.controller.account;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.store.dto.request.account.LoginRequest;
import com.ecommerce.store.dto.request.account.RefreshRequest;
import com.ecommerce.store.dto.request.account.RegisterRequest;
import com.ecommerce.store.dto.response.account.TokenResponse;
import com.ecommerce.store.dto.response.account.UserResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.service.interfaces.account.AuthService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

	private final AuthService authService;

	@PostMapping("/register")
	@RateLimited({ RateLimitRule.REGISTER, RateLimitRule.REGISTER_DAY })
	@ResponseStatus(HttpStatus.CREATED)
	UserResponse register(@Valid @RequestBody RegisterRequest request) {
		return authService.register(request);
	}

	@PostMapping("/login")
	@RateLimited(RateLimitRule.LOGIN)
	TokenResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	/** Those that work are counted by token only, failed ones by network too; both in the service. */
	@PostMapping("/refresh")
	@RateLimited({})
	TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
		return authService.refresh(request.refreshToken());
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(@Valid @RequestBody RefreshRequest request) {
		authService.logout(request.refreshToken());
	}

}
