package com.ecommerce.store.controller.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.Containers;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.TestClock;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;
import com.ecommerce.store.service.interfaces.order.CheckoutService;

/** The storefront sends one Idempotency-Key per checkout visit and relies on these answers. */
@IntegrationTest
class IdempotencyTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private CheckoutService checkout;

	@Autowired
	private TestClock clock;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	@Test
	void theSameKeyAndBasketGiveTheSameOrderEvenOnceTheCartIsEmpty() {
		long variant = variant(5);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 2);
		String key = key();
		Answer first = place(token, CheckoutTests.checkout("COD", null), key);
		assertThat(first.status()).isEqualTo(201);
		Answer again = place(token, CheckoutTests.checkout("COD", null), key);
		assertThat(again.status()).isEqualTo(201);
		assertThat(again.json().get("id").asLong()).isEqualTo(first.json().get("id").asLong());
		assertThat(Shop.stock(api, variant)).as("taken once").isEqualTo(3);
		assertThat(jdbc.sql("select count(*) from orders o join order_items i on i.order_id = o.id where i.variant_id = ?")
			.params(variant).query(Integer.class).single()).isEqualTo(1);
	}

	@Test
	void anotherCheckoutWithTheKeyOrAnotherBuyerIsRefused() {
		long variant = variant(5);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 1);
		String key = key();
		place(token, CheckoutTests.checkout("COD", null), key);

		Map<String, Object> changed = CheckoutTests.checkout("COD", null);
		changed.put("shippingMethod", "Express");
		Answer reused = place(token, changed, key);
		assertThat(reused.status()).isEqualTo(422);
		assertThat(reused.json().get("code").asString()).isEqualTo("IDEMPOTENCY_KEY_REUSED");

		String other = people.customer().accessToken();
		Shop.add(api, other, variant, 1);
		Answer theirs = place(other, CheckoutTests.checkout("COD", null), key);
		assertThat(theirs.status()).isEqualTo(409);
		assertThat(theirs.json().has("code")).as("no detail").isFalse();

		assertThat(place(token, CheckoutTests.checkout("COD", null), "k".repeat(81)).status()).isEqualTo(400);
	}

	/** Another request holds the key: after the 3 s lock timeout the answer tells the page to keep the key. */
	@Test
	void aKeyStillBeingUsedAnswersRequestInProgress() throws Exception {
		long variant = variant(5);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 1);
		String key = key();
		try (Connection other = Containers.connect("matessa", "matessa_app")) {
			other.setAutoCommit(false);
			try (PreparedStatement hold = other.prepareStatement(
					"insert into shop.idempotency_requests (idem_key, requester, request_hash, created_at) values (?, 'u:0', 'x', now())")) {
				hold.setString(1, key);
				hold.executeUpdate();
			}
			Answer busy = place(token, CheckoutTests.checkout("COD", null), key);
			assertThat(busy.status()).isEqualTo(409);
			assertThat(busy.json().get("code").asString()).isEqualTo("REQUEST_IN_PROGRESS");
			other.rollback();
		}
		assertThat(place(token, CheckoutTests.checkout("COD", null), key).status()).as("free again").isEqualTo(201);
	}

	/** The commit itself fails: the order may or may not exist, so the answer is REQUEST_IN_PROGRESS, never 5xx. */
	@Test
	void anUnknownCommitResultAnswersRequestInProgressAndTheRetryGivesOneOrder() throws Exception {
		long variant = variant(5);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 1);
		String key = key();
		Map<String, Object> body = CheckoutTests.checkout("COD", null);
		body.put("shippingMethod", "fail-at-commit");
		try (Connection owner = Containers.connect("matessa", "matessa_owner"); Statement sql = owner.createStatement()) {
			sql.execute("""
					create or replace function shop.fail_at_commit() returns trigger language plpgsql as $$
					begin
					  if new.shipping_method = 'fail-at-commit' then raise exception 'connection lost while committing'; end if;
					  return null;
					end $$""");
			sql.execute("""
					create constraint trigger fail_at_commit after insert on shop.orders
					deferrable initially deferred for each row execute function shop.fail_at_commit()""");
			try {
				Answer unknown = place(token, body, key);
				assertThat(unknown.status()).isEqualTo(409);
				assertThat(unknown.json().get("code").asString()).isEqualTo("REQUEST_IN_PROGRESS");
			}
			finally {
				sql.execute("drop trigger fail_at_commit on shop.orders");
				sql.execute("drop function shop.fail_at_commit()");
			}
		}
		assertThat(Shop.stock(api, variant)).as("nothing was kept").isEqualTo(5);
		Answer retried = place(token, body, key);
		assertThat(retried.status()).isEqualTo(201);
		assertThat(place(token, body, key).json().get("id").asLong()).isEqualTo(retried.json().get("id").asLong());
		assertThat(Shop.stock(api, variant)).isEqualTo(4);
	}

	@Test
	void keysAreForgottenAfterADay() {
		long variant = variant(5);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 1);
		String key = key();
		place(token, CheckoutTests.checkout("COD", null), key);
		assertThat(checkout.forgetOldKeys()).as("still young").isZero();
		clock.advance(Duration.ofHours(25));
		assertThat(checkout.forgetOldKeys()).isPositive();
		assertThat(jdbc.sql("select count(*) from idempotency_requests where idem_key = ?").params(key).query(Integer.class).single())
			.isZero();
	}

	private Answer place(String token, Map<String, Object> body, String key) {
		return api.send("POST", CheckoutTests.ORDERS, body, token, Map.of("Idempotency-Key", key));
	}

	private long variant(int stock) {
		return Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 25, stock));
	}

	private static String key() {
		return "checkout-" + UUID.randomUUID();
	}

}
