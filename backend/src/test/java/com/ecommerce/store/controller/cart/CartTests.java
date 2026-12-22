package com.ecommerce.store.controller.cart;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;

@IntegrationTest
class CartTests {

	static final String CART = "/api/cart";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void theFirstReadCreatesAnEmptyCart() {
		Person shopper = people.customer();
		JsonNode cart = api.get(CART, shopper.accessToken()).json();
		assertShape(cart, "CartResponse");
		assertThat(cart.get("cartId").isNull()).isFalse();
		assertThat(cart.get("userId").asLong()).isEqualTo(shopper.id());
		assertThat(cart.get("items")).isEmpty();
		assertThat(cart.get("subtotal").decimalValue()).isEqualByComparingTo("0");
		assertThat(api.get(CART, shopper.accessToken()).json().get("cartId").asLong()).isEqualTo(cart.get("cartId").asLong());
		assertThat(api.get(CART, null).status()).isEqualTo(401);
	}

	@Test
	void addingAddsUpNeverAboveTwentyAndKeepsTheOrderAdded() {
		String staff = people.manager().accessToken();
		long tea = variantOf(product(staff, 120));
		long cup = variantOf(product(staff, 45));
		String token = people.customer().accessToken();

		Answer first = add(token, cup, 2);
		assertThat(first.status()).isEqualTo(201);
		assertShape(first.json(), "CartResponse");
		add(token, tea, 3);
		JsonNode cart = add(token, cup, 1).json();
		assertThat(cart.get("items").findValuesAsString("productVariantId")).containsExactly(String.valueOf(cup), String.valueOf(tea));
		JsonNode line = cart.get("items").get(0);
		assertThat(line.get("quantity").asInt()).isEqualTo(3);
		assertThat(line.get("unitPrice").decimalValue()).isEqualByComparingTo("45");
		assertThat(line.get("lineTotal").decimalValue()).isEqualByComparingTo("135");
		assertThat(line.get("productName").asString()).isEqualTo("Gourd");
		assertThat(line.get("stockQuantity").asInt()).isEqualTo(30);
		assertThat(cart.get("subtotal").decimalValue()).isEqualByComparingTo("495");

		assertThat(add(token, cup, 20).json().get("items").get(0).get("quantity").asInt()).as("stops at 20").isEqualTo(20);
		assertThat(add(token, cup, 21).status()).isEqualTo(400);
	}

	@Test
	void anUnavailableVariantCannotBeAddedAndAnUnavailableLineIsLeftOutOfTheSubtotal() {
		String staff = people.manager().accessToken();
		long gone = product(staff, 10);
		long kept = product(staff, 30);
		long goneVariant = variantOf(gone);
		String token = people.customer().accessToken();
		add(token, goneVariant, 2);
		add(token, variantOf(kept), 1);
		api.delete("/api/products/" + gone, staff);

		JsonNode cart = api.get(CART, token).json();
		JsonNode line = cart.get("items").get(0);
		assertThat(line.get("available").asBoolean()).isFalse();
		assertThat(line.get("lineTotal").isNull()).isTrue();
		assertThat(line.get("unitPrice").decimalValue()).isEqualByComparingTo("10");
		assertThat(cart.get("subtotal").decimalValue()).isEqualByComparingTo("30");

		Answer refused = add(token, goneVariant, 1);
		assertThat(refused.status()).isEqualTo(400);
		assertThat(refused.message()).isEqualTo("Variant is not available: " + goneVariant);
		assertThat(add(token, 1_000_000_000_000_001L, 1).message()).isEqualTo("Variant is not available: 1000000000000001");
	}

	@Test
	void pricesComeFromPricingWithTheBestDiscount() {
		String staff = people.manager().accessToken();
		long product = product(staff, 200);
		api.post("/api/discounts", Map.of("productId", product, "type", "PERCENTAGE", "value", 25, "validFrom", "2026-01-01T00:00:00Z",
				"validTo", "2099-01-01T00:00:00Z"), staff);
		JsonNode cart = add(people.customer().accessToken(), variantOf(product), 2).json();
		assertThat(cart.get("items").get(0).get("unitPrice").decimalValue()).isEqualByComparingTo("150");
		assertThat(cart.get("subtotal").decimalValue()).isEqualByComparingTo("300");
	}

	@Test
	void linesAreChangedAndRemovedOnlyByTheirOwner() {
		String staff = people.manager().accessToken();
		long variant = variantOf(product(staff, 50));
		String owner = people.customer().accessToken();
		String other = people.customer().accessToken();
		long item = add(owner, variant, 1).json().get("items").get(0).get("id").asLong();

		Answer theirs = api.put(CART + "/items/" + item, Map.of("quantity", 5), other);
		assertThat(theirs.status()).isEqualTo(404);
		assertThat(theirs.message()).isEqualTo("Cart item not found: " + item);
		assertThat(api.delete(CART + "/items/" + item, other).status()).isEqualTo(404);

		JsonNode changed = api.put(CART + "/items/" + item, Map.of("quantity", 5), owner).json();
		assertThat(changed.get("items").get(0).get("quantity").asInt()).isEqualTo(5);
		assertThat(api.put(CART + "/items/" + item, Map.of("quantity", 0), owner).status()).isEqualTo(400);
		assertThat(api.delete(CART + "/items/" + item, owner).status()).isEqualTo(204);
		assertThat(api.get(CART, owner).json().get("items")).isEmpty();

		add(owner, variant, 2);
		assertThat(api.delete(CART, owner).status()).isEqualTo(204);
		assertThat(api.get(CART, owner).json().get("items")).isEmpty();
		assertThat(api.delete(CART, people.customer().accessToken()).status()).as("no cart yet").isEqualTo(204);
	}

	private Answer add(String token, long variant, int quantity) {
		return api.post(CART + "/items", Map.of("productVariantId", variant, "quantity", quantity), token);
	}

	private long product(String staff, int price) {
		long category = api.post("/api/categories", Map.of("name", "Gourds", "slug", "c-" + UUID.randomUUID(), "displayOrder", 0), staff)
			.json().get("id").asLong();
		return api.post("/api/products", Map.of("categoryId", category, "name", "Gourd", "slug", "p-" + UUID.randomUUID(), "basePrice",
				price, "stockQuantity", 30), staff).json().get("id").asLong();
	}

	private long variantOf(long product) {
		return api.get("/api/products/" + product + "/variants", null).json().get(0).get("id").asLong();
	}

}
