package com.ecommerce.store.controller.catalog;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;

@IntegrationTest
class VariantTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void aRealVariantTakesOverFromTheDefault() {
		String staff = people.manager().accessToken();
		long product = product(staff, "Venom Atlas Helmet", "2000");
		Answer created = api.post(variants(product), variant("XL", "Black", null, 4), staff);
		assertThat(created.status()).as(created.text()).isEqualTo(201);
		assertShape(created.json(), "ProductVariantResponse");
		assertThat(created.json().get("sku").asString()).matches("VAH-BLA-XL-\\d{2,}");
		assertThat(created.json().get("defaultVariant").asBoolean()).isFalse();
		assertThat(created.json().get("stockQuantity").asInt()).isEqualTo(4);

		JsonNode listed = api.get(variants(product), null).json();
		assertThat(listed).hasSize(1);
		assertThat(listed.get(0).get("id").asLong()).isEqualTo(created.json().get("id").asLong());
	}

	@Test
	void theSkuIsGeneratedAndNeverChanges() {
		String staff = people.manager().accessToken();
		long product = product(staff, "Bombilla Pro", "300");
		Map<String, Object> body = variant("M", "Silver", null, 1);
		body.put("sku", "MY-OWN-SKU");
		JsonNode first = api.post(variants(product), body, staff).json();
		JsonNode second = api.post(variants(product), variant("M", "Silver", null, 1), staff).json();
		String sku = first.get("sku").asString();
		assertThat(sku).startsWith("BP-SIL-M-");
		assertThat(second.get("sku").asString()).startsWith("BP-SIL-M-").isNotEqualTo(sku);

		Answer changed = api.put("/api/variants/" + first.get("id").asLong(), variant("L", "Gold", "350", 2), staff);
		assertThat(changed.json().get("sku").asString()).isEqualTo(sku);
		assertThat(changed.json().get("size").asString()).isEqualTo("L");
		assertThat(changed.json().get("listPrice").decimalValue()).isEqualByComparingTo("350.00");
	}

	@Test
	void theDefaultVariantCannotBeRemovedAndComesBackWithZeroStock() {
		String staff = people.manager().accessToken();
		long product = product(staff, "Classic Tin", "12");
		long own = api.get(variants(product), null).json().get(0).get("id").asLong();
		Answer refused = api.delete("/api/variants/" + own, staff);
		assertThat(refused.status()).isEqualTo(400);
		assertThat(refused.message()).isEqualTo("This is the product's own stock; set it to 0 instead, or delete the product.");

		Answer ownChanged = api.put("/api/variants/" + own, variant("XL", "Red", null, 9), staff);
		assertThat(ownChanged.json().get("size").isNull()).as("the default keeps no size").isTrue();
		assertThat(ownChanged.json().get("color").isNull()).isTrue();

		long real = api.post(variants(product), variant("S", null, null, 3), staff).json().get("id").asLong();
		assertThat(api.delete("/api/variants/" + real, staff).status()).isEqualTo(204);
		JsonNode listed = api.get(variants(product), null).json();
		assertThat(listed).hasSize(1);
		assertThat(listed.get(0).get("id").asLong()).isEqualTo(own);
		assertThat(listed.get(0).get("stockQuantity").asInt()).isZero();
	}

	@Test
	void eachVariationKeepsItsOwnDescriptionButTheDefaultNone() {
		String staff = people.manager().accessToken();
		long product = product(staff, "Masala Mate", "500");
		long own = api.get(variants(product), null).json().get(0).get("id").asLong();
		Map<String, Object> ownBody = variant(null, null, null, 5);
		ownBody.put("description", "Not kept: the product's own description is the one shown.");
		Answer ownSaved = api.put("/api/variants/" + own, ownBody, staff);
		assertThat(ownSaved.json().get("description").isNull()).as("the default keeps no description").isTrue();

		Map<String, Object> small = variant("100g", null, null, 3);
		small.put("description", "  **About 40 cups.**\n- one gourd a day  ");
		Answer created = api.post(variants(product), small, staff);
		assertThat(created.status()).as(created.text()).isEqualTo(201);
		long id = created.json().get("id").asLong();
		assertThat(created.json().get("description").asString()).isEqualTo("**About 40 cups.**\n- one gourd a day");
		Answer blankBig = api.post(variants(product), variant("250g", null, null, 3), staff);
		assertThat(blankBig.json().get("description").isNull()).as("a variant without one is sent as null").isTrue();

		JsonNode listed = api.get(variants(product), null).json();
		assertThat(listed.get(0).get("description").asString()).isEqualTo("**About 40 cups.**\n- one gourd a day");
		assertShape(listed.get(1), "ProductVariantResponse");

		Map<String, Object> blank = variant("100g", null, null, 3);
		blank.put("description", "   ");
		assertThat(api.put("/api/variants/" + id, blank, staff).json().get("description").isNull()).as("blank is none").isTrue();

		Map<String, Object> tooLong = variant("100g", null, null, 3);
		tooLong.put("description", "x".repeat(4001));
		assertThat(api.put("/api/variants/" + id, tooLong, staff).status()).isEqualTo(400);
	}

	@Test
	void availabilityFollowsProductAndVariantNotStock() {
		String staff = people.manager().accessToken();
		long product = product(staff, "Yerba Classic", "8.5");
		long variant = api.post(variants(product), variant("1kg", null, "9.99", 0), staff).json().get("id").asLong();
		Answer price = api.get("/api/variants/" + variant, null);
		assertShape(price.json(), "VariantPriceStockResponse");
		assertThat(price.json().get("available").asBoolean()).as("no stock, still available").isTrue();
		assertThat(price.json().get("effectivePrice").decimalValue()).isEqualByComparingTo("9.99");
		assertThat(price.json().get("productName").asString()).isEqualTo("Yerba Classic");

		api.delete(ProductTests.PATH + "/" + product, staff);
		assertThat(api.get("/api/variants/" + variant, null).json().get("available").asBoolean()).isFalse();
	}

	@Test
	void variantsCreatedAtOnceGetDifferentSkus() throws Exception {
		String staff = people.manager().accessToken();
		long product = product(staff, "Race Gourd", "20");
		CountDownLatch go = new CountDownLatch(1);
		Set<String> skus = new HashSet<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
			List<Future<Answer>> answers = new ArrayList<>();
			for (int i = 0; i < 6; i++) {
				answers.add(pool.submit(() -> {
					go.await();
					return api.post(variants(product), variant("M", "Brown", null, 1), staff);
				}));
			}
			go.countDown();
			for (Future<Answer> answer : answers) {
				assertThat(answer.get().status()).isEqualTo(201);
				skus.add(answer.get().json().get("sku").asString());
			}
		}
		assertThat(skus).hasSize(6);
	}

	@Test
	void stockIsCheckedAndUnknownVariantsAreNotFound() {
		String staff = people.manager().accessToken();
		long product = product(staff, "Checked", "5");
		Answer noStock = api.post(variants(product), variant("M", null, null, null), staff);
		assertThat(noStock.status()).isEqualTo(400);
		assertThat(noStock.json().get("fieldErrors").propertyNames()).contains("stockQuantity");
		assertThat(api.get("/api/variants/1000000000000001", null).status()).isEqualTo(404);
		assertThat(api.post(variants(1_000_000_000_000_001L), variant("M", null, null, 1), staff).status()).isEqualTo(404);
	}

	private long product(String staff, String name, String price) {
		long category = CategoryTestsSupport.create(api, staff, null);
		Answer answer = api.post(ProductTests.PATH, ProductTests.body(category, name, ProductTests.slug(), price, 5), staff);
		assertThat(answer.status()).as(answer.text()).isEqualTo(201);
		return answer.json().get("id").asLong();
	}

	private static String variants(long product) {
		return ProductTests.PATH + "/" + product + "/variants";
	}

	private static Map<String, Object> variant(String size, String color, String priceOverride, Integer stock) {
		Map<String, Object> body = new HashMap<>();
		body.put("size", size);
		body.put("color", color);
		body.put("priceOverride", (priceOverride == null) ? null : new BigDecimal(priceOverride));
		body.put("stockQuantity", stock);
		body.put("restockLevel", 2);
		return body;
	}

}
