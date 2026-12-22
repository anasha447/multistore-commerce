package com.ecommerce.store.controller.engagement;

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

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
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

	/** Anybody can type an invented email, so a sign-up gives no discount, and nobody learns who is on the list. */
	@Test
	void aSignUpGivesNoCodeAndARepeatAnswersTheSame() {
		String email = "news-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		int before = coupons();
		Answer first = api.post("/api/subscribers", Map.of("email", email), null);
		assertThat(first.status()).isEqualTo(201);
		assertShape(first.json(), "SubscribeResponse");
		assertThat(first.json().get("couponCode").isNull()).isTrue();
		assertThat(first.json().get("discountPercent").asInt()).isZero();
		assertThat(first.json().get("message").asString()).isEqualTo("You're on the list.");
		Answer again = api.post("/api/subscribers", Map.of("email", email.toUpperCase()), null);
		assertThat(again.status()).isEqualTo(201);
		assertThat(again.json()).isEqualTo(first.json());
		assertThat(coupons()).isEqualTo(before);

		JsonNode listed = api.get("/api/subscribers?size=1000", people.manager().accessToken()).json();
		assertShape(listed, "Page<SubscriberResponse>");
		assertThat(listed.get("content").findValuesAsString("email")).containsOnlyOnce(email);
	}

	@Test
	void twoFirstSignUpsAtOnceAreOneSubscriber() throws Exception {
		String email = "twice-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		List<Callable<Integer>> both = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			both.add(() -> api.post("/api/subscribers", Map.of("email", email), null).status());
		}
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> answer : pool.invokeAll(both)) {
				assertThat(answer.get()).isEqualTo(201);
			}
		}
		assertThat(jdbc.sql("select count(*) from subscribers where email = ?").params(email).query(Integer.class).single()).isEqualTo(1);
	}

	private int coupons() {
		return jdbc.sql("select count(*) from coupons where code like 'WELCOME15-%'").query(Integer.class).single();
	}

}
