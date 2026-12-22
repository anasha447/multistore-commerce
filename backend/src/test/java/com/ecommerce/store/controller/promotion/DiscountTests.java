package com.ecommerce.store.controller.promotion;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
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
import com.ecommerce.store.controller.catalog.ProductTests;

@IntegrationTest
class DiscountTests {

	private static final Instant NOW = Instant.now();

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void aProductShowsItsOwnDiscountsAndThoseOfEveryCategoryAboveIt() {
		Person manager = people.manager();
		String staff = manager.accessToken();
		long top = category(staff, null);
		long middle = category(staff, top);
		long bottom = category(staff, middle);
		long product = product(staff, bottom);
		long elsewhere = category(staff, null);
		String path = "/api/products/" + product + "/discounts";
		assertThat(api.get(path, null).json()).isEmpty();

		long own = create(staff, discount("productId", product, "PERCENTAGE", 10)).json().get("id").asLong();
		long fromTop = create(staff, discount("categoryId", top, "FIXED_AMOUNT", 50)).json().get("id").asLong();
		create(staff, discount("categoryId", elsewhere, "PERCENTAGE", 5));

		JsonNode listed = api.get(path, null).json();
		assertShape(listed, "List<DiscountResponse>");
		assertThat(ProductTests.ids(listed)).containsExactly(own, fromTop);
		JsonNode first = listed.get(0);
		assertThat(first.get("active").asBoolean()).as("active missing means true").isTrue();
		assertThat(first.get("createdBy").asLong()).isEqualTo(manager.id());
		assertThat(first.get("value").decimalValue()).isEqualByComparingTo("10.00");
		assertShape(api.get("/api/discounts/" + own, null).json(), "DiscountResponse");
	}

	@Test
	void onlyWhatAppliesNowIsListedButEachCanStillBeRead() {
		String staff = people.manager().accessToken();
		long product = product(staff, category(staff, null));
		Map<String, Object> future = discount("productId", product, "PERCENTAGE", 10);
		future.put("validFrom", NOW.plus(1, ChronoUnit.DAYS).toString());
		future.put("validTo", NOW.plus(2, ChronoUnit.DAYS).toString());
		Map<String, Object> past = discount("productId", product, "PERCENTAGE", 10);
		past.put("validFrom", NOW.minus(2, ChronoUnit.DAYS).toString());
		past.put("validTo", NOW.minus(1, ChronoUnit.DAYS).toString());
		Map<String, Object> off = discount("productId", product, "PERCENTAGE", 10);
		off.put("active", false);
		long later = create(staff, future).json().get("id").asLong();
		create(staff, past);
		long inactive = create(staff, off).json().get("id").asLong();

		assertThat(api.get("/api/products/" + product + "/discounts", null).json()).isEmpty();
		assertThat(api.get("/api/discounts/" + later, null).status()).isEqualTo(200);
		assertThat(api.get("/api/discounts/" + inactive, null).json().get("active").asBoolean()).isFalse();
	}

	@Test
	void theRulesAreChecked() {
		String staff = people.manager().accessToken();
		long category = category(staff, null);
		long product = product(staff, category);
		Map<String, Object> both = discount("productId", product, "PERCENTAGE", 10);
		both.put("categoryId", category);
		refused(staff, both, "Set exactly one of productId or categoryId");
		Map<String, Object> neither = discount("productId", product, "PERCENTAGE", 10);
		neither.remove("productId");
		refused(staff, neither, "Set exactly one of productId or categoryId");
		Map<String, Object> backwards = discount("productId", product, "PERCENTAGE", 10);
		backwards.put("validTo", backwards.get("validFrom"));
		refused(staff, backwards, "validTo must be after validFrom");
		refused(staff, discount("productId", product, "PERCENTAGE", 100.01), "A percentage discount cannot exceed 100");
		refused(staff, discount("productId", 1_000_000_000_000_001L, "FIXED_AMOUNT", 5), "Product not found: 1000000000000001");
		refused(staff, discount("categoryId", 1_000_000_000_000_001L, "FIXED_AMOUNT", 5), "Category not found: 1000000000000001");
		assertThat(create(staff, discount("productId", product, "PERCENTAGE", 100)).status()).isEqualTo(201);
		assertThat(create(staff, discount("productId", product, "FIXED_AMOUNT", 500)).status()).as("more than the price is allowed")
			.isEqualTo(201);
	}

	@Test
	void updatingKeepsTheCreatorAndDeletingRemovesIt() {
		Person manager = people.manager();
		long product = product(manager.accessToken(), category(manager.accessToken(), null));
		long id = create(manager.accessToken(), discount("productId", product, "PERCENTAGE", 10)).json().get("id").asLong();
		String path = "/api/discounts/" + id;
		assertThat(api.get(path, null).json().get("value").decimalValue()).isEqualByComparingTo("10");

		String admin = people.admin().accessToken();
		Answer changed = api.put(path, discount("productId", product, "PERCENTAGE", 12.345), admin);
		assertThat(changed.status()).isEqualTo(200);
		assertThat(changed.json().get("value").decimalValue()).isEqualByComparingTo("12.35");
		assertThat(changed.json().get("createdBy").asLong()).isEqualTo(manager.id());
		assertThat(api.get(path, null).json().get("value").decimalValue()).as("cleared after the commit").isEqualByComparingTo("12.35");

		assertThat(api.delete(path, admin).status()).isEqualTo(204);
		assertThat(api.get(path, null).status()).isEqualTo(404);
		assertThat(api.get("/api/products/" + product + "/discounts", null).json()).isEmpty();
		assertThat(api.put(path, discount("productId", product, "PERCENTAGE", 10), admin).message()).isEqualTo("Discount not found.");
	}

	@Test
	void unknownThingsAnswer404AndShoppersCannotWrite() {
		assertThat(api.get("/api/products/1000000000000001/discounts", null).message()).isEqualTo("Product not found.");
		assertThat(api.get("/api/discounts/1000000000000001", null).message()).isEqualTo("Discount not found.");
		String shopper = people.customer().accessToken();
		assertThat(create(shopper, discount("productId", 1_000_000_000_000_001L, "PERCENTAGE", 10)).status()).isEqualTo(403);
	}

	private void refused(String staff, Map<String, Object> body, String message) {
		Answer answer = create(staff, body);
		assertThat(answer.status()).as(message).isEqualTo(400);
		assertThat(answer.message()).isEqualTo(message);
	}

	private Answer create(String token, Map<String, Object> body) {
		return api.post("/api/discounts", body, token);
	}

	static Map<String, Object> discount(String target, long id, String type, Number value) {
		return new HashMap<>(Map.of(target, id, "type", type, "value", value, "validFrom",
				NOW.minus(1, ChronoUnit.HOURS).toString(), "validTo", NOW.plus(30, ChronoUnit.DAYS).toString()));
	}

	private long category(String staff, Long parent) {
		Map<String, Object> body = new HashMap<>(Map.of("name", "Spices", "slug", "c-" + UUID.randomUUID(), "displayOrder", 0));
		if (parent != null) {
			body.put("parentId", parent);
		}
		return api.post("/api/categories", body, staff).json().get("id").asLong();
	}

	private long product(String staff, long category) {
		return api.post("/api/products", Map.of("categoryId", category, "name", "Cardamom blend", "slug", "p-" + UUID.randomUUID(),
				"basePrice", 400), staff).json().get("id").asLong();
	}

}
