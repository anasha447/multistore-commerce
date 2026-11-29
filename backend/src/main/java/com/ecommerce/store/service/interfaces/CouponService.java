package com.ecommerce.store.service.interfaces;

import java.math.BigDecimal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.CouponRequest;
import com.ecommerce.store.dto.request.CouponValidateRequest;
import com.ecommerce.store.dto.response.CouponResponse;
import com.ecommerce.store.dto.response.CouponValidationResponse;

/** Owns coupons and their redemptions. Nothing here is cached: limits are read from Postgres. */
public interface CouponService {

	Page<CouponResponse> list(Pageable pageable);

	CouponResponse get(Long id);

	CouponResponse create(CouponRequest request);

	CouponResponse update(Long id, CouponRequest request);

	/** Deactivates it. */
	void delete(Long id);

	/** A preview: never consumes a use. A bad code is an answer, not an error. */
	CouponValidationResponse validate(CouponValidateRequest request);

	/**
	 * In the order transaction: locks the coupon, checks it and the customer's earlier uses, claims one use and
	 * records it for the order. Answers the coupon amount. 409 "Coupon not applicable: ..." when it cannot be used.
	 *
	 * @param customerKey u:&lt;user id&gt;, or e:&lt;lower-cased email&gt; for a guest
	 */
	BigDecimal claim(String code, String customerKey, String orderNumber, BigDecimal subtotal);

	/**
	 * In the caller's transaction: a single-use percentage code for one customer, valid 30 days, named WELCOME15-
	 * and six characters from SecureRandom (CHECKOUT-AND-ORDERS section 5). Answers the code.
	 */
	String issueWelcome(int percent);

	/** In the order transaction: gives the order's use back. Nothing happens the second time, or without a use. */
	void giveBack(String orderNumber);

}
