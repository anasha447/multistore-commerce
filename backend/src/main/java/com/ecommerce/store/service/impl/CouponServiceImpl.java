package com.ecommerce.store.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.dto.request.CouponRequest;
import com.ecommerce.store.dto.request.CouponValidateRequest;
import com.ecommerce.store.dto.response.CouponResponse;
import com.ecommerce.store.dto.response.CouponValidationResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.Coupon;
import com.ecommerce.store.model.enums.DiscountType;
import com.ecommerce.store.repository.CouponRepository;
import com.ecommerce.store.repository.CouponUseRepository;
import com.ecommerce.store.service.Paging;
import com.ecommerce.store.service.Pricing;
import com.ecommerce.store.service.interfaces.AuditService;
import com.ecommerce.store.service.interfaces.CouponService;

@Service
@RequiredArgsConstructor
class CouponServiceImpl implements CouponService {

	private static final BigDecimal ZERO = new BigDecimal("0.00");

	/** No 0, O, 1, I or L: a code read aloud is not misheard. */
	private static final String WELCOME_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

	private static final SecureRandom RANDOM = new SecureRandom();

	private final CouponRepository coupons;

	private final CouponUseRepository uses;

	private final AuditService audit;

	private final TransactionTemplate transaction;

	private final Clock clock;

	@Override
	@Transactional(readOnly = true)
	public Page<CouponResponse> list(Pageable pageable) {
		return coupons.findAll(Paging.sorted(pageable, Sort.by("createdAt"), "createdAt", "code", "validUntil"))
			.map(CouponResponse::from);
	}

	@Override
	@Transactional(readOnly = true)
	public CouponResponse get(Long id) {
		return CouponResponse.from(find(id));
	}

	@Override
	public CouponResponse create(CouponRequest request) {
		return save(null, request);
	}

	@Override
	public CouponResponse update(Long id, CouponRequest request) {
		return save(id, request);
	}

	@Override
	@Transactional
	public void delete(Long id) {
		Coupon coupon = find(id);
		CouponResponse before = CouponResponse.from(coupon);
		coupon.setActive(false);
		audit.record("COUPON_DELETED", "coupon", id, before, CouponResponse.from(coupon));
	}

	@Override
	@Transactional(readOnly = true)
	public CouponValidationResponse validate(CouponValidateRequest request) {
		Optional<Coupon> found = coupons.findByCode(request.code());
		if (found.isEmpty()) {
			return new CouponValidationResponse(false, request.code(), null, null, ZERO, "Coupon not found");
		}
		Coupon coupon = found.get();
		Optional<String> problem = problem(coupon, request.subtotal());
		return new CouponValidationResponse(problem.isEmpty(), coupon.getCode(), coupon.getDiscountType(),
				coupon.getDiscountValue(), problem.isEmpty() ? amount(coupon, request.subtotal()) : ZERO, problem.orElse("Valid"));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public BigDecimal claim(String code, String customerKey, String orderNumber, BigDecimal subtotal) {
		Coupon coupon = coupons.lockByCode(code).orElseThrow(() -> notApplicable("Coupon not found"));
		Optional<String> problem = problem(coupon, subtotal);
		if (problem.isPresent()) {
			throw notApplicable(problem.get());
		}
		boolean usedUp = coupon.getPerUserLimit() != null && uses.countOpen(coupon.getId(), customerKey) >= coupon.getPerUserLimit();
		if (usedUp || !uses.claim(coupon.getId())) {
			throw notApplicable("Coupon usage limit reached");
		}
		uses.addRedemption(coupon.getId(), customerKey, orderNumber);
		return amount(coupon, subtotal);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public String issueWelcome(int percent) {
		String code;
		do {
			StringBuilder name = new StringBuilder("WELCOME15-");
			for (int i = 0; i < 6; i++) {
				name.append(WELCOME_ALPHABET.charAt(RANDOM.nextInt(WELCOME_ALPHABET.length())));
			}
			code = name.toString();
		}
		while (coupons.existsByCode(code));
		Instant now = clock.instant();
		Coupon coupon = new Coupon();
		coupon.setCode(code);
		coupon.setDiscountType(DiscountType.PERCENTAGE);
		coupon.setDiscountValue(BigDecimal.valueOf(percent).setScale(2, RoundingMode.HALF_UP));
		coupon.setMaxUses(1);
		coupon.setPerUserLimit(1);
		coupon.setValidFrom(now);
		coupon.setValidUntil(now.plus(Duration.ofDays(30)));
		coupon.setActive(true);
		coupons.save(coupon);
		return code;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void giveBack(String orderNumber) {
		uses.giveBack(orderNumber).ifPresent(uses::release);
	}

	/** BUSINESS-RULES section 3, in this order; the first that applies. */
	private Optional<String> problem(Coupon coupon, BigDecimal subtotal) {
		Instant now = clock.instant();
		if (!coupon.isActive()) {
			return Optional.of("Coupon is not active");
		}
		if (now.isBefore(coupon.getValidFrom()) || !now.isBefore(coupon.getValidUntil())) {
			return Optional.of("Coupon is expired or not yet valid");
		}
		if (coupon.getMaxUses() != null && coupon.getUsedCount() >= coupon.getMaxUses()) {
			return Optional.of("Coupon usage limit reached");
		}
		if (coupon.getMinSpend() != null && subtotal.compareTo(coupon.getMinSpend()) < 0) {
			return Optional.of("Subtotal is below the minimum spend of " + coupon.getMinSpend().setScale(2).toPlainString());
		}
		return Optional.empty();
	}

	private static BigDecimal amount(Coupon coupon, BigDecimal subtotal) {
		return Pricing.couponAmount(new Pricing.Reduction(coupon.getDiscountType(), coupon.getDiscountValue()), subtotal);
	}

	/** A code taken at the same moment by another request still answers 409, not a database error. */
	private CouponResponse save(Long id, CouponRequest request) {
		if (!request.validUntil().isAfter(request.validFrom())) {
			throw ApiException.badRequest("validUntil must be after validFrom");
		}
		try {
			return transaction.execute(status -> {
				Coupon coupon = (id == null) ? new Coupon() : find(id);
				CouponResponse before = (id == null) ? null : CouponResponse.from(coupon);
				boolean taken = (id == null) ? coupons.existsByCode(request.code()) : coupons.existsByCodeAndIdNot(request.code(), id);
				if (taken) {
					throw codeTaken(request.code());
				}
				coupon.setCode(request.code());
				coupon.setDiscountType(request.discountType());
				coupon.setDiscountValue(request.discountValue().setScale(2, RoundingMode.HALF_UP));
				coupon.setMinSpend((request.minSpend() == null) ? null : request.minSpend().setScale(2, RoundingMode.HALF_UP));
				coupon.setMaxUses(request.maxUses());
				coupon.setPerUserLimit(request.perUserLimit());
				coupon.setValidFrom(request.validFrom());
				coupon.setValidUntil(request.validUntil());
				coupon.setActive(request.active() == null || request.active());
				Coupon saved = coupons.saveAndFlush(coupon);
				CouponResponse after = CouponResponse.from(saved);
				audit.record((id == null) ? "COUPON_CREATED" : "COUPON_UPDATED", "coupon", saved.getId(), before, after);
				return after;
			});
		}
		catch (DataIntegrityViolationException ex) {
			throw coupons.existsByCode(request.code()) ? codeTaken(request.code()) : ex;
		}
	}

	private Coupon find(Long id) {
		return coupons.findById(id).orElseThrow(() -> ApiException.notFound("Coupon not found."));
	}

	private static ApiException codeTaken(String code) {
		return ApiException.conflict("Coupon code already exists: " + code);
	}

	private static ApiException notApplicable(String reason) {
		return ApiException.conflict("Coupon not applicable: " + reason);
	}

}
