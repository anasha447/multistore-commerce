package com.ecommerce.store.controller.cart;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.SqlCounter;

/** GET /api/cart is called on every page: lines cached per account, prices and stock read with the cart. */
@IntegrationTest
class CartCacheTests {

	private static final String CART = "/api/cart";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private SqlCounter sql;

	@Test
	void fiftyLinesNeedNoMoreStatementsThanOne() {
		String staff = people.manager().accessToken();
		List<Long> variants = variants(staff, 51);
		String small = people.customer().accessToken();
		String big = people.customer().accessToken();
		add(small, variants.get(0), 1);
		for (long variant : variants.subList(0, 50)) {
			add(big, variant, 2);
		}
		assertThat(api.post(CART + "/items", Map.of("productVariantId", variants.get(50), "quantity", 1), big).message())
			.isEqualTo("A basket can hold at most 50 different items");

		int smallCold = read(small);
		int bigCold = read(big);
		int smallWarm = read(small);
		int bigWarm = read(big);
		assertThat(api.get(CART, big).json().get("items")).hasSize(50);
		assertThat(bigCold).as("first read").isEqualTo(smallCold);
		assertThat(bigWarm).as("lines cached").isEqualTo(smallWarm).isLessThan(bigCold).isLessThanOrEqualTo(5);
	}

	@Test
	void eachChangeIsSeenRightAfterItsCommitAndPricesAreNeverCachedWithTheLines() {
		String staff = people.manager().accessToken();
		List<Long> variants = variants(staff, 2);
		String token = people.customer().accessToken();
		assertThat(api.get(CART, token).json().get("items")).isEmpty();
		long item = add(token, variants.get(0), 1).get("items").get(0).get("id").asLong();
		read(token);
		assertThat(lines(token)).hasSize(1);
		api.put(CART + "/items/" + item, Map.of("quantity", 4), token);
		assertThat(lines(token).get(0).get("quantity").asInt()).isEqualTo(4);
		add(token, variants.get(1), 1);
		assertThat(lines(token)).hasSize(2);
		api.delete(CART + "/items/" + item, token);
		assertThat(lines(token)).hasSize(1);

		long product = api.get("/api/variants/" + variants.get(1), null).json().get("productId").asLong();
		api.post("/api/discounts", Map.of("productId", product, "type", "FIXED_AMOUNT", "value", 5, "validFrom", "2026-01-01T00:00:00Z",
				"validTo", "2099-01-01T00:00:00Z"), staff);
		assertThat(lines(token).get(0).get("unitPrice").decimalValue()).as("price read with the cart").isEqualByComparingTo("15");

		api.delete(CART, token);
		assertThat(lines(token)).isEmpty();
	}

	@Test
	void anAccountIsNeverServedAnotherAccountsLines() {
		List<Long> variants = variants(people.manager().accessToken(), 2);
		String mira = people.customer().accessToken();
		String dev = people.customer().accessToken();
		add(mira, variants.get(0), 1);
		add(dev, variants.get(1), 3);
		for (int i = 0; i < 2; i++) {
			assertThat(lines(mira).get(0).get("productVariantId").asLong()).isEqualTo(variants.get(0));
			assertThat(lines(dev).get(0).get("productVariantId").asLong()).isEqualTo(variants.get(1));
		}
		assertThat(api.get(CART, mira).json().get("cartId")).isNotEqualTo(api.get(CART, dev).json().get("cartId"));
	}

	private int read(String token) {
		return sql.during(() -> assertThat(api.get(CART, token).status()).isEqualTo(200));
	}

	private JsonNode lines(String token) {
		return api.get(CART, token).json().get("items");
	}

	private JsonNode add(String token, long variant, int quantity) {
		return api.post(CART + "/items", Map.of("productVariantId", variant, "quantity", quantity), token).json();
	}

	/** Real variants of one product, each with its own size. */
	private List<Long> variants(String staff, int count) {
		long category = api.post("/api/categories", Map.of("name", "Packs", "slug", "c-" + UUID.randomUUID(), "displayOrder", 0), staff)
			.json().get("id").asLong();
		long product = api.post("/api/products", Map.of("categoryId", category, "name", "Mate pack", "slug", "p-" + UUID.randomUUID(),
				"basePrice", 20), staff).json().get("id").asLong();
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			ids.add(api.post("/api/products/" + product + "/variants", Map.of("size", "S" + i, "stockQuantity", 5), staff)
				.json().get("id").asLong());
		}
		return ids;
	}

}
