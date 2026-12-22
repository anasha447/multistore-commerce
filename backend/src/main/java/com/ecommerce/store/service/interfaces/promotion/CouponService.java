package com.ecommerce.store.service.interfaces.promotion;

import java.math.BigDecimal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.request.promotion.CouponRequest;
import com.ecommerce.store.dto.request.promotion.CouponValidateRequest;
import com.ecommerce.store.dto.response.promotion.CouponResponse;
import com.ecommerce.store.dto.response.promotion.CouponValidationResponse;

/** Owns coupons and their redemptions. Nothing here is cached: limits are read from Postgres. */
public interface CouponService {

	Page<CouponResponse> list(Pageable pageable);

	CouponResponse get(Long id);

	CouponResponse create(CouponRequest request);

	CouponResponse update(Long id, CouponRequest request);

	/** Deactivates it. */
	void delete(Long id);

	/** A preview for whoever asks: never consumes a use. A bad code is an answer, not an error. */
	CouponValidationResponse validate(CouponValidateRequest request);

	/**
	 * In the order transaction: locks the coupon, checks it and the customer's earlier uses, claims one use and
	 * records it for the order. Answers the coupon amount. 409 "Coupon not applicable: ..." when it cannot be used.
	 *
	 * @param customerKey u:&lt;user id&gt;, or e:&lt;lower-cased email&gt; for a guest
	 */
	BigDecimal claim(String code, String customerKey, String orderNumber, BigDecimal subtotal);

	/** In the order transaction: gives the order's use back. Nothing happens the second time, or without a use. */
	void giveBack(String orderNumber);

}
