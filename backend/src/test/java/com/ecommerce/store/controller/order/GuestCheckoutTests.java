package com.ecommerce.store.controller.order;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;

@IntegrationTest
class GuestCheckoutTests {

	static final String GUEST = "/api/orders/guest";

	private static final String TRACK = "/api/orders/track";

	private static final String CANCEL = "/api/orders/track/cancel";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void aGuestPlacesAnOrderAndTracksItWithNumberAndEmail() {
		long variant = variant(40, 6);
		String email = "Guest-" + UUID.randomUUID().toString().substring(0, 8) + "@Example.com";
		Answer placed = api.post(GUEST, guest(email, List.of(line(variant, 1), line(variant, 2)), null), null);
		assertThat(placed.status()).isEqualTo(201);
		JsonNode order = placed.json();
		assertShape(order, "OrderResponse");
		assertThat(order.get("userId").isNull()).isTrue();
		assertThat(order.get("customerEmail").asString()).as("the email the guest ordered with").isEqualTo(email.toLowerCase());
		assertThat(order.get("customerName").asString()).as("the recipient").isEqualTo("Mira Das");
		assertThat(order.get("items")).hasSize(1);
		assertThat(order.get("items").get(0).get("quantity").asInt()).as("merged").isEqualTo(3);
		assertThat(order.get("total").decimalValue()).isEqualByComparingTo("120");
		assertThat(Shop.stock(api, variant)).isEqualTo(3);

		String number = order.get("orderNumber").asString();
		JsonNode tracked = api.get(TRACK + "?number=" + number + "&email=" + email.toLowerCase(), null).json();
		assertThat(tracked.get("id").asLong()).isEqualTo(order.get("id").asLong());
		assertNothingPersonal(tracked);
		assertThat(order.get("shippingAddress").asString()).as("whoever places it gets it back").contains("Mira Das");
		Answer wrongEmail = api.get(TRACK + "?number=" + number + "&email=someone@example.com", null);
		assertThat(wrongEmail.status()).isEqualTo(404);
		assertThat(wrongEmail.message()).isEqualTo("Order not found.");
		assertThat(api.get(TRACK + "?number=" + number, null).status()).as("both are needed").isEqualTo(400);
	}

	@Test
	void aGuestCancelsWithTheNumberAndEmailUntilItShips() {
		String staff = people.manager().accessToken();
		long variant = variant(250, 4);
		String email = People.email();
		JsonNode order = api.post(GUEST, guest(email, List.of(line(variant, 2)), null), null).json();
		String number = order.get("orderNumber").asString();
		assertThat(Shop.stock(api, variant)).isEqualTo(2);

		Answer wrongEmail = api.post(CANCEL, Map.of("number", number, "email", "someone@example.com"), null);
		assertThat(wrongEmail.status()).isEqualTo(404);
		assertThat(api.post(CANCEL, Map.of("number", number), null).status()).as("both are needed").isEqualTo(400);

		Answer cancelled = api.post(CANCEL, Map.of("number", " " + number + " ", "email", email.toUpperCase()), null);
		assertThat(cancelled.status()).isEqualTo(200);
		assertShape(cancelled.json(), "OrderResponse");
		assertNothingPersonal(cancelled.json());
		assertThat(cancelled.json().get("status").asString()).isEqualTo("CANCELLED");
		assertThat(Shop.stock(api, variant)).as("the stock is back").isEqualTo(4);
		assertThat(api.post(CANCEL, Map.of("number", number, "email", email), null).status()).as("twice").isEqualTo(409);

		JsonNode shipped = api.post(GUEST, guest(email, List.of(line(variant, 1)), null), null).json();
		long id = shipped.get("id").asLong();
		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		api.put("/api/orders/" + id + "/status", Map.of("status", "SHIPPED"), staff);
		Answer late = api.post(CANCEL, Map.of("number", shipped.get("orderNumber").asString(), "email", email), null);
		assertThat(late.status()).isEqualTo(409);
		assertThat(late.message()).isEqualTo("Order cannot be cancelled after it has shipped");
	}

	@Test
	void anAccountOrderIsTrackedAndCancelledWithTheAccountsEmail() {
		long variant = variant(10, 5);
		People.Person shopper = people.customer();
		Shop.add(api, shopper.accessToken(), variant, 1);
		String number = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), shopper.accessToken()).json()
			.get("orderNumber").asString();
		assertThat(api.get(TRACK + "?number=" + number + "&email=someone-else@example.com", null).status()).isEqualTo(404);
		assertThat(api.get(TRACK + "?number=" + number + "&email=" + shopper.email().toUpperCase(), null).status()).isEqualTo(200);
		assertNothingPersonal(api.get(TRACK + "?number=" + number + "&email=" + shopper.email(), null).json());
		assertThat(api.post(CANCEL, Map.of("number", number, "email", "someone-else@example.com"), null).status()).isEqualTo(404);
		var cancelled = api.post(CANCEL, Map.of("number", number, "email", shopper.email()), null);
		assertThat(cancelled.status()).isEqualTo(200);
		assertThat(cancelled.json().get("status").asString()).isEqualTo("CANCELLED");
	}

	/** A number and an email are enough to follow an order, not to learn where somebody lives. */
	private static void assertNothingPersonal(JsonNode order) {
		for (String field : List.of("shippingAddress", "userId", "transactionId")) {
			assertThat(order.get(field).isNull()).as(field).isTrue();
		}
	}

	@Test
	void couponLimitsCountByTheGuestsEmail() {
		String staff = people.manager().accessToken();
		long variant = variant(100, 10);
		String code = "G" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		api.post("/api/coupons", Map.of("code", code, "discountType", "PERCENTAGE", "discountValue", 10, "perUserLimit", 1,
				"validFrom", "2026-01-01T00:00:00Z", "validUntil", "2099-01-01T00:00:00Z"), staff);
		String email = "once-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		Answer first = api.post(GUEST, guest(email, List.of(line(variant, 1)), code), null);
		assertThat(first.json().get("discountAmount").decimalValue()).isEqualByComparingTo("10");
		Answer again = api.post(GUEST, guest(email.toUpperCase(), List.of(line(variant, 1)), code), null);
		assertThat(again.status()).isEqualTo(409);
		assertThat(again.message()).isEqualTo("Coupon not applicable: Coupon usage limit reached");
		assertThat(api.post(GUEST, guest("other-" + email, List.of(line(variant, 1)), code), null).status()).isEqualTo(201);
	}

	@Test
	void aGuestRetryWithTheKeyGivesTheSameOrderAndBadBasketsAreRefused() {
		long variant = variant(15, 5);
		String email = "retry-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		Map<String, Object> body = guest(email, List.of(line(variant, 2)), null);
		Map<String, String> key = Map.of("Idempotency-Key", "guest-" + UUID.randomUUID());
		long first = api.send("POST", GUEST, body, null, key).json().get("id").asLong();
		assertThat(api.send("POST", GUEST, body, null, key).json().get("id").asLong()).isEqualTo(first);
		assertThat(Shop.stock(api, variant)).isEqualTo(3);

		assertThat(api.post(GUEST, guest(email, List.of(), null), null).status()).isEqualTo(400);
		Answer unknown = api.post(GUEST, guest(email, List.of(line(1_000_000_000_000_001L, 1)), null), null);
		assertThat(unknown.status()).isEqualTo(409);
		assertThat(unknown.message()).isEqualTo("Variant is not available: 1000000000000001");
		Map<String, Object> badEmail = guest("not-an-email", List.of(line(variant, 1)), null);
		assertThat(api.post(GUEST, badEmail, null).status()).isEqualTo(400);
	}

	private long variant(int price, int stock) {
		return Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), price, stock));
	}

	static Map<String, Object> line(long variant, int quantity) {
		return Map.of("productVariantId", variant, "quantity", quantity);
	}

	static Map<String, Object> guest(String email, List<Map<String, Object>> items, String coupon) {
		Map<String, Object> body = new HashMap<>(CheckoutTests.checkout("COD", coupon));
		body.put("guestEmail", email);
		body.put("items", items);
		return body;
	}

}
