package com.ecommerce.store.controller.promotion;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import com.ecommerce.store.dto.request.promotion.CouponRequest;
import com.ecommerce.store.dto.request.promotion.CouponValidateRequest;
import com.ecommerce.store.dto.response.promotion.CouponResponse;
import com.ecommerce.store.dto.response.promotion.CouponValidationResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.service.interfaces.promotion.CouponService;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
class CouponController {

	private final CouponService couponService;

	@GetMapping
	Page<CouponResponse> list(Pageable pageable) {
		return couponService.list(pageable);
	}

	@GetMapping("/{id}")
	CouponResponse get(@PathVariable Long id) {
		return couponService.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	CouponResponse create(@Valid @RequestBody CouponRequest request) {
		return couponService.create(request);
	}

	@PutMapping("/{id}")
	CouponResponse update(@PathVariable Long id, @Valid @RequestBody CouponRequest request) {
		return couponService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		couponService.delete(id);
	}

	@PostMapping("/validate")
	@RateLimited(RateLimitRule.COUPON)
	CouponValidationResponse validate(@Valid @RequestBody CouponValidateRequest request) {
		return couponService.validate(request);
	}

}
