package com.ecommerce.store.controller;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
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
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api;
import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;

@IntegrationTest
class ContactTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void aGuestWritesAndStaffResolve() {
		Answer sent = api.post("/api/contact", Map.of("email", "Mira@Example.com", "queryType", "Order", "message", "Where is my mate?"), null);
		assertThat(sent.status()).isEqualTo(201);
		assertShape(sent.json(), "ContactQueryResponse");
		assertThat(sent.json().get("status").asString()).isEqualTo("OPEN");
		long id = sent.json().get("id").asLong();

		String staff = people.manager().accessToken();
		JsonNode page = api.get("/api/contact?size=1000", staff).json();
		assertShape(page, "Page<ContactQueryResponse>");
		assertThat(page.get("content").get(0).get("id").asLong()).as("newest first").isEqualTo(id);
		JsonNode resolved = api.send("PATCH", "/api/contact/" + id + "/status", Map.of("status", "RESOLVED"), staff).json();
		assertThat(resolved.get("status").asString()).isEqualTo("RESOLVED");
		assertThat(api.get("/api/contact", people.customer().accessToken()).status()).isEqualTo(403);
		assertThat(api.post("/api/contact", Map.of("email", "not-an-email", "queryType", "x", "message", "y"), null).status())
			.isEqualTo(400);
	}

	@Test
	void theFirstSignUpGetsAWelcomeCodeAndARepeatNeverSeesIt() {
		String email = "News-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		Answer first = api.post("/api/subscribers", Map.of("email", email), null);
		assertThat(first.status()).isEqualTo(201);
		assertShape(first.json(), "SubscribeResponse");
		String code = first.json().get("couponCode").asString();
		assertThat(code).matches("WELCOME15-[ABCDEFGHJKMNPQRSTUVWXYZ2-9]{6}");
		assertThat(first.json().get("discountPercent").asInt()).isEqualTo(15);
		assertThat(first.json().get("message").asString()).isEqualTo("Welcome aboard! Use this code for 15% off your first order.");
		assertThat(jdbc.sql("""
				select discount_type || ' ' || discount_value || ' ' || max_uses || ' ' || per_user_limit
				  || ' ' || extract(day from valid_until - valid_from) from coupons where code = ?""").params(code).query(String.class)
			.single()).isEqualTo("PERCENTAGE 15.00 1 1 30");

		Answer again = api.post("/api/subscribers", Map.of("email", email.toUpperCase()), null);
		assertThat(again.status()).isEqualTo(201);
		assertThat(again.json().get("couponCode").isNull()).isTrue();
		assertThat(again.json().get("message").asString())
			.isEqualTo("You're already on the list \u2014 your welcome code was issued when you first signed up.");

		JsonNode listed = api.get("/api/subscribers?size=1000", people.manager().accessToken()).json();
		assertShape(listed, "Page<SubscriberResponse>");
		assertThat(listed.get("content").findValuesAsString("email")).contains(email.toLowerCase());
	}

	@Test
	void twoFirstSignUpsAtOnceGiveOneCode() throws Exception {
		String email = "twice-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		List<Callable<JsonNode>> both = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			both.add(() -> api.post("/api/subscribers", Map.of("email", email), null).json());
		}
		ExecutorService pool = Executors.newFixedThreadPool(2);
		List<JsonNode> answers = new ArrayList<>();
		for (Future<JsonNode> answer : pool.invokeAll(both)) {
			answers.add(answer.get());
		}
		pool.shutdown();
		assertThat(answers).filteredOn(answer -> !answer.get("couponCode").isNull()).hasSize(1);
		assertThat(jdbc.sql("select count(*) from coupons where code in (select coupon_code from subscribers where email = ?)")
			.params(email).query(Integer.class).single()).isEqualTo(1);
		assertThat(jdbc.sql("select count(*) from coupons where code like 'WELCOME15-%' and created_at > now() - interval '1 minute'"
				+ " and code not in (select coupon_code from subscribers where coupon_code is not null)").query(Integer.class).single())
			.as("the loser left no coupon").isZero();
	}

}
