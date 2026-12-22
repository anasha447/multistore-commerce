package com.ecommerce.store.controller.promotion;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.service.interfaces.promotion.CouponService;

@IntegrationTest
class CouponTests {

	private static final Instant NOW = Instant.now();

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private CouponService couponService;

	@Autowired
	private TransactionTemplate transaction;

	@Test
	void staffManageCouponsAndDeletingDeactivates() {
		String staff = people.manager().accessToken();
		String code = code();
		Answer created = api.post("/api/coupons", coupon(code, "PERCENTAGE", 15), staff);
		assertThat(created.status()).isEqualTo(201);
		assertShape(created.json(), "CouponResponse");
		assertThat(created.json().get("active").asBoolean()).as("active missing means true").isTrue();
		assertThat(created.json().get("usedCount").asInt()).isZero();
		long id = created.json().get("id").asLong();

		Answer again = api.post("/api/coupons", coupon(code, "FIXED_AMOUNT", 5), staff);
		assertThat(again.status()).isEqualTo(409);
		assertThat(again.message()).isEqualTo("Coupon code already exists: " + code);
		Map<String, Object> backwards = coupon(code(), "PERCENTAGE", 10);
		backwards.put("validUntil", backwards.get("validFrom"));
		assertThat(api.post("/api/coupons", backwards, staff).message()).isEqualTo("validUntil must be after validFrom");

		JsonNode page = api.get("/api/coupons?size=1000", staff).json();
		assertShape(page, "Page<CouponResponse>");
		assertThat(page.get("content").findValuesAsString("code")).contains(code);
		assertThat(api.get("/api/coupons", people.customer().accessToken()).status()).isEqualTo(403);
		assertThat(api.get("/api/coupons?sort=id", staff).status()).isEqualTo(400);

		Map<String, Object> changed = coupon(code, "PERCENTAGE", 20);
		assertThat(api.put("/api/coupons/" + id, changed, staff).json().get("discountValue").decimalValue()).isEqualByComparingTo("20");
		assertThat(api.delete("/api/coupons/" + id, staff).status()).isEqualTo(204);
		assertThat(api.get("/api/coupons/" + id, staff).json().get("active").asBoolean()).isFalse();
		assertThat(api.get("/api/coupons/1000000000000001", staff).message()).isEqualTo("Coupon not found.");
	}

	@Test
	void validateGivesTheFirstReasonInOrderAndNeverUsesTheCoupon() {
		String staff = people.manager().accessToken();
		assertInvalid("NO-SUCH-" + code(), "100", "Coupon not found");

		Map<String, Object> inactive = coupon(code(), "PERCENTAGE", 10);
		inactive.put("active", false);
		inactive.put("validUntil", NOW.minus(1, ChronoUnit.HOURS).toString());
		inactive.put("validFrom", NOW.minus(2, ChronoUnit.DAYS).toString());
		api.post("/api/coupons", inactive, staff);
		assertInvalid((String) inactive.get("code"), "100", "Coupon is not active");

		Map<String, Object> later = coupon(code(), "PERCENTAGE", 10);
		later.put("validFrom", NOW.plus(1, ChronoUnit.DAYS).toString());
		api.post("/api/coupons", later, staff);
		assertInvalid((String) later.get("code"), "100", "Coupon is expired or not yet valid");

		Map<String, Object> once = coupon(code(), "PERCENTAGE", 10);
		once.put("maxUses", 1);
		once.put("minSpend", 500);
		long onceId = api.post("/api/coupons", once, staff).json().get("id").asLong();
		assertInvalid((String) once.get("code"), "499.99", "Subtotal is below the minimum spend of 500.00");
		jdbc.sql("update coupons set used_count = 1 where id = ?").params(onceId).update();
		assertInvalid((String) once.get("code"), "499.99", "Coupon usage limit reached");

		String code = code();
		long id = api.post("/api/coupons", coupon(code, "PERCENTAGE", 15), staff).json().get("id").asLong();
		for (int i = 0; i < 3; i++) {
			JsonNode valid = validate(code, "333.33").json();
			assertShape(valid, "CouponValidationResponse");
			assertThat(valid.get("valid").asBoolean()).isTrue();
			assertThat(valid.get("message").asString()).isEqualTo("Valid");
			assertThat(valid.get("discountAmount").decimalValue()).isEqualByComparingTo("50.00");
		}
		assertThat(api.get("/api/coupons/" + id, staff).json().get("usedCount").asInt()).as("a preview").isZero();

		String fixed = code();
		api.post("/api/coupons", coupon(fixed, "FIXED_AMOUNT", 300), staff);
		assertThat(validate(fixed, "120").json().get("discountAmount").decimalValue()).as("never more than the subtotal")
			.isEqualByComparingTo("120.00");
	}

	@Test
	void tenCustomersAtOnceOnAOneUseCouponGiveOneSuccess() throws Exception {
		String code = code();
		Map<String, Object> body = coupon(code, "FIXED_AMOUNT", 50);
		body.put("maxUses", 1);
		long id = api.post("/api/coupons", body, people.manager().accessToken()).json().get("id").asLong();
		List<Callable<Boolean>> buyers = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			String customer = "u:" + i;
			buyers.add(() -> {
				try {
					return transaction.execute(status -> couponService.claim(code, customer, "ORD-" + UUID.randomUUID(),
							new BigDecimal("400")) != null);
				}
				catch (ApiException ex) {
					assertThat(ex.getMessage()).isEqualTo("Coupon not applicable: Coupon usage limit reached");
					return false;
				}
			});
		}
		ExecutorService pool = Executors.newFixedThreadPool(10);
		int succeeded = 0;
		for (Future<Boolean> result : pool.invokeAll(buyers)) {
			succeeded += result.get() ? 1 : 0;
		}
		pool.shutdown();
		assertThat(succeeded).isEqualTo(1);
		assertThat(usedCount(id)).isEqualTo(1);
		assertThat(jdbc.sql("select count(*) from coupon_redemptions where coupon_id = ?").params(id).query(Integer.class).single())
			.isEqualTo(1);
	}

	@Test
	void eachCustomerHasTheirOwnLimitAndAUseCanBeGivenBack() {
		String staff = people.manager().accessToken();
		String code = code();
		Map<String, Object> body = coupon(code, "PERCENTAGE", 10);
		body.put("perUserLimit", 1);
		long id = api.post("/api/coupons", body, staff).json().get("id").asLong();
		assertThat(claim(code, "u:41", "A-" + code)).isEqualByComparingTo("20.00");
		assertThatThrownBy(() -> claim(code, "u:41", "B-" + code))
			.hasMessage("Coupon not applicable: Coupon usage limit reached");
		claim(code, "u:42", "C-" + code);
		assertThat(usedCount(id)).isEqualTo(2);

		assertThat(api.put("/api/coupons/" + id, body, staff).json().get("usedCount").asInt()).as("a staff edit keeps the count")
			.isEqualTo(2);

		transaction.executeWithoutResult(status -> couponService.giveBack("A-" + code));
		transaction.executeWithoutResult(status -> couponService.giveBack("A-" + code));
		transaction.executeWithoutResult(status -> couponService.giveBack("ORD-NEVER"));
		assertThat(usedCount(id)).as("given back once").isEqualTo(1);
		claim(code, "u:41", "D-" + code);
		assertThat(usedCount(id)).isEqualTo(2);
	}

	@Test
	void thePreviewKnowsWhoAsks() {
		String code = code();
		Map<String, Object> body = coupon(code, "PERCENTAGE", 10);
		body.put("perUserLimit", 1);
		api.post("/api/coupons", body, people.manager().accessToken());
		assertThat(validate(code, "200").json().get("valid").asBoolean()).as("a guest").isTrue();

		Person shopper = people.customer();
		Map<String, Object> question = Map.of("code", code, "subtotal", 200);
		assertThat(api.post("/api/coupons/validate", question, shopper.accessToken()).json().get("valid").asBoolean()).isTrue();
		long user = api.get("/api/users/me", shopper.accessToken()).json().get("id").asLong();
		claim(code, "u:" + user, "E-" + code);
		assertThat(api.post("/api/coupons/validate", question, shopper.accessToken()).json().get("message").asString())
			.isEqualTo("Coupon usage limit reached");
	}

	@Test
	void aBadCouponAtCheckoutIsAConflictWithTheReason() {
		String code = code();
		Map<String, Object> body = coupon(code, "PERCENTAGE", 10);
		body.put("minSpend", 1000);
		api.post("/api/coupons", body, people.manager().accessToken());
		assertThatThrownBy(() -> claim(code, "u:1", "ORD-" + UUID.randomUUID()))
			.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(409))
			.hasMessage("Coupon not applicable: Subtotal is below the minimum spend of 1000.00");
		assertThatThrownBy(() -> claim("NO-" + code, "u:1", "ORD-" + UUID.randomUUID()))
			.hasMessage("Coupon not applicable: Coupon not found");
	}

	private BigDecimal claim(String code, String customer, String order) {
		return transaction.execute(status -> couponService.claim(code, customer, order, new BigDecimal("200")));
	}

	private int usedCount(long id) {
		return jdbc.sql("select used_count from coupons where id = ?").params(id).query(Integer.class).single();
	}

	private void assertInvalid(String code, String subtotal, String message) {
		JsonNode answer = validate(code, subtotal).json();
		assertThat(answer.get("valid").asBoolean()).as(message).isFalse();
		assertThat(answer.get("message").asString()).isEqualTo(message);
		assertThat(answer.get("discountAmount").decimalValue()).isEqualByComparingTo("0.00");
	}

	private Answer validate(String code, String subtotal) {
		Answer answer = api.post("/api/coupons/validate", Map.of("code", code, "subtotal", new BigDecimal(subtotal)), null);
		assertThat(answer.status()).isEqualTo(200);
		return answer;
	}

	private static String code() {
		return "T" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
	}

	static Map<String, Object> coupon(String code, String type, Number value) {
		return new HashMap<>(Map.of("code", code, "discountType", type, "discountValue", value, "validFrom",
				NOW.minus(1, ChronoUnit.HOURS).toString(), "validUntil", NOW.plus(30, ChronoUnit.DAYS).toString()));
	}

}
