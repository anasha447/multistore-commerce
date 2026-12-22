package com.ecommerce.store.controller.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.TestClock;

/** effectivePrice comes from Pricing, and no cached price lives past a discount's start or end (CACHING.md). */
@IntegrationTest
class EffectivePriceTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private StringRedisTemplate redis;

	@Autowired
	private TestClock clock;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	@Test
	void variantsShowTheBestDiscountOfTheProductAndItsCategories() {
		String staff = people.manager().accessToken();
		long top = category(staff, null);
		long product = product(staff, category(staff, top), 400);
		String variants = "/api/products/" + product + "/variants";
		long variant = api.get(variants, null).json().get(0).get("id").asLong();
		assertThat(price(api.get(variants, null).json().get(0))).isEqualByComparingTo("400.00");

		discount(staff, "categoryId", top, "PERCENTAGE", 10, clock.instant().minusSeconds(60), clock.instant().plus(Duration.ofDays(1)));
		JsonNode listed = api.get(variants, null).json().get(0);
		assertThat(listed.get("listPrice").decimalValue()).isEqualByComparingTo("400");
		assertThat(price(listed)).as("seen right after the commit").isEqualByComparingTo("360.00");

		discount(staff, "productId", product, "FIXED_AMOUNT", 50, clock.instant().minusSeconds(60), clock.instant().plus(Duration.ofDays(1)));
		assertThat(price(api.get(variants, null).json().get(0))).isEqualByComparingTo("350.00");
		assertThat(price(api.get("/api/variants/" + variant, null).json())).isEqualByComparingTo("350.00");

		JsonNode added = api.post(variants, Map.of("size", "1kg", "priceOverride", 700, "stockQuantity", 2), staff).json();
		assertThat(price(added)).as("a write answer too").isEqualByComparingTo("630.00");
	}

	@Test
	void anEntryLivesNoLongerThanUntilTheNextDiscountStarts() {
		String staff = people.manager().accessToken();
		long product = product(staff, category(staff, null), 200);
		long variant = api.get("/api/products/" + product + "/variants", null).json().get(0).get("id").asLong();
		Instant starts = clock.instant().plusSeconds(90);
		discount(staff, "productId", product, "PERCENTAGE", 25, starts, starts.plus(Duration.ofDays(1)));

		assertThat(price(api.get("/api/products/" + product + "/variants", null).json().get(0))).as("not yet").isEqualByComparingTo("200.00");
		assertThat(api.get("/api/products/" + product + "/discounts", null).json()).isEmpty();
		assertThat(price(api.get("/api/variants/" + variant, null).json())).isEqualByComparingTo("200.00");
		assertThat(lifetime("variants", product)).isBetween(1L, 90L);
		assertThat(lifetime("variant", variant)).isBetween(1L, 90L);
		assertThat(lifetime("discounts", product)).isBetween(1L, 90L);

		clock.advance(Duration.ofSeconds(91));
		redis.delete(key("variants", product));
		assertThat(price(api.get("/api/products/" + product + "/variants", null).json().get(0))).as("once started").isEqualByComparingTo("150.00");
	}

	@Test
	void anEntryLivesNoLongerThanUntilTheDiscountEnds() {
		String staff = people.manager().accessToken();
		long product = product(staff, category(staff, null), 80);
		Instant ends = clock.instant().plusSeconds(45);
		discount(staff, "productId", product, "FIXED_AMOUNT", 30, clock.instant().minusSeconds(60), ends);
		assertThat(price(api.get("/api/products/" + product + "/variants", null).json().get(0))).isEqualByComparingTo("50.00");
		assertThat(lifetime("variants", product)).isBetween(1L, 45L);

		clock.advance(Duration.ofSeconds(46));
		redis.delete(key("variants", product));
		assertThat(price(api.get("/api/products/" + product + "/variants", null).json().get(0))).as("once ended").isEqualByComparingTo("80.00");
	}

	/** Seconds the cached entry has left. */
	private long lifetime(String cache, long id) {
		String key = key(cache, id);
		assertThat(redis.hasKey(key)).as(cache + " cached").isTrue();
		return redis.getExpire(key);
	}

	/** Catalog entries carry the group's generation (CacheSpec). */
	private String key(String cache, long id) {
		String generation = java.util.Objects.requireNonNullElse(redis.opsForValue().get("s:matessa:gen:catalog"), "0");
		return "s:matessa:v1:" + cache + ":" + generation + ":" + id;
	}

	private static java.math.BigDecimal price(JsonNode variant) {
		return variant.get("effectivePrice").decimalValue();
	}

	private void discount(String staff, String target, long id, String type, int value, Instant from, Instant to) {
		assertThat(api.post("/api/discounts", Map.of(target, id, "type", type, "value", value, "validFrom", from.toString(),
				"validTo", to.toString()), staff).status()).isEqualTo(201);
	}

	private long category(String staff, Long parent) {
		Map<String, Object> body = new HashMap<>(Map.of("name", "Blends", "slug", "c-" + UUID.randomUUID(), "displayOrder", 0));
		if (parent != null) {
			body.put("parentId", parent);
		}
		return api.post("/api/categories", body, staff).json().get("id").asLong();
	}

	private long product(String staff, long category, int price) {
		return api.post("/api/products", Map.of("categoryId", category, "name", "Ginger mate", "slug", "p-" + UUID.randomUUID(),
				"basePrice", price), staff).json().get("id").asLong();
	}

}
