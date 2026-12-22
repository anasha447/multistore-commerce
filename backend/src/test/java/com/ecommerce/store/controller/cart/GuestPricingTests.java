package com.ecommerce.store.controller.cart;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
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

@IntegrationTest
class GuestPricingTests {

	private static final String PRICE = "/api/cart/price";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void aGuestBasketGetsTheSameQuoteAsTheServerCart() {
		String staff = people.manager().accessToken();
		long discounted = product(staff, 99.99);
		api.post("/api/discounts", Map.of("productId", discounted, "type", "PERCENTAGE", "value", 15, "validFrom",
				"2026-01-01T00:00:00Z", "validTo", "2099-01-01T00:00:00Z"), staff);
		long plain = product(staff, 30);
		long first = variantOf(discounted);
		long second = variantOf(plain);
		String shopper = people.customer().accessToken();
		api.post("/api/cart/items", line(first, 3), shopper);
		JsonNode cart = api.post("/api/cart/items", line(second, 2), shopper).json();

		JsonNode guest = price(List.of(line(first, 3), line(second, 2)), 200).json();
		assertShape(guest, "CartResponse");
		assertThat(guest.get("cartId").isNull()).isTrue();
		assertThat(guest.get("userId").isNull()).isTrue();
		assertThat(guest.get("subtotal").decimalValue()).isEqualTo(cart.get("subtotal").decimalValue());
		for (int i = 0; i < 2; i++) {
			JsonNode mine = cart.get("items").get(i);
			JsonNode theirs = guest.get("items").get(i);
			for (String field : new String[] { "productVariantId", "productName", "sku", "unitPrice", "quantity", "lineTotal",
					"available", "stockQuantity" }) {
				assertThat(theirs.get(field)).as(field).isEqualTo(mine.get(field));
			}
			assertThat(theirs.get("id").asLong()).as("a guest line is known by its variant").isEqualTo(theirs.get("productVariantId").asLong());
		}
		assertThat(guest.get("items").get(0).get("unitPrice").decimalValue()).isEqualByComparingTo("84.99");
	}

	@Test
	void duplicatesAreMergedAndUnknownVariantsComeBackEmpty() {
		long variant = variantOf(product(people.manager().accessToken(), 10));
		JsonNode guest = price(List.of(line(variant, 2), line(1_000_000_000_000_001L, 1), line(variant, 3)), 200).json();
		assertThat(guest.get("items")).hasSize(2);
		assertThat(guest.get("items").get(0).get("quantity").asInt()).isEqualTo(5);
		JsonNode unknown = guest.get("items").get(1);
		for (String field : new String[] { "productName", "sku", "unitPrice", "lineTotal" }) {
			assertThat(unknown.get(field).isNull()).as(field).isTrue();
		}
		assertThat(unknown.get("available").asBoolean()).isFalse();
		assertThat(unknown.get("stockQuantity").asInt()).isZero();
		assertThat(guest.get("subtotal").decimalValue()).isEqualByComparingTo("50");
		assertThat(price(List.of(), 200).json().get("items")).isEmpty();
	}

	@Test
	void theLimitsHold() {
		long variant = variantOf(product(people.manager().accessToken(), 10));
		assertThat(price(List.of(line(variant, 15), line(variant, 6)), 400).message()).isEqualTo("At most 20 units of one item: " + variant);
		price(List.of(line(variant, 21)), 400);
		List<Map<String, Object>> many = new ArrayList<>();
		for (int i = 0; i < 51; i++) {
			many.add(line(1_000_000_000_000_001L + i, 1));
		}
		price(many, 400);
	}

	private Answer price(List<Map<String, Object>> items, int status) {
		Answer answer = api.post(PRICE, Map.of("items", items), null);
		assertThat(answer.status()).isEqualTo(status);
		return answer;
	}

	private static Map<String, Object> line(long variant, int quantity) {
		return Map.of("productVariantId", variant, "quantity", quantity);
	}

	private long product(String staff, Number price) {
		long category = api.post("/api/categories", Map.of("name", "Herbs", "slug", "c-" + UUID.randomUUID(), "displayOrder", 0), staff)
			.json().get("id").asLong();
		return api.post("/api/products", Map.of("categoryId", category, "name", "Herbal mate", "slug", "p-" + UUID.randomUUID(),
				"basePrice", price, "stockQuantity", 9), staff).json().get("id").asLong();
	}

	private long variantOf(long product) {
		return api.get("/api/products/" + product + "/variants", null).json().get(0).get("id").asLong();
	}

}
