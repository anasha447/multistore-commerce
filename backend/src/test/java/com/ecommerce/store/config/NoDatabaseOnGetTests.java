package com.ecommerce.store.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.SqlCounter;
import com.ecommerce.store.security.DeniedAccounts;
import com.ecommerce.store.service.interfaces.InventoryService;

/** The second read of a cached answer sends nothing to Postgres (CACHING.md). */
@IntegrationTest
class NoDatabaseOnGetTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private SqlCounter sql;

	@Autowired
	private StringRedisTemplate redis;

	@Autowired
	private DeniedAccounts deniedAccounts;

	@Autowired
	private InventoryService inventory;

	@Autowired
	private TransactionTemplate transaction;

	@ParameterizedTest
	@ValueSource(strings = { "/api/users/me", "/api/users/me/addresses", "/api/users/me/addresses?page=1&size=5&sort=createdAt,desc" })
	void aShoppersSecondReadNeedsNoStatement(String path) {
		Person person = people.customer();
		assertThat(read(path, person)).as("first").isPositive();
		assertThat(read(path, person)).as("second").isZero();
	}

	@Test
	void afterAChangeTheNextReadIsFreshAndTheOneAfterIsFree() {
		Person person = people.customer();
		read("/api/users/me", person);
		api.put("/api/users/me", Map.of("firstName", "Mira", "lastName", "Das"), person.accessToken());
		assertThat(api.get("/api/users/me", person.accessToken()).json().get("firstName").asString()).isEqualTo("Mira");
		assertThat(read("/api/users/me", person)).isZero();

		String addresses = "/api/users/me/addresses";
		read(addresses, person);
		Map<String, Object> body = Map.of("line1", "12 MG Road", "city", "Bengaluru", "postalCode", "560001", "country", "India",
				"type", "HOME");
		long id = api.post(addresses, body, person.accessToken()).json().get("id").asLong();
		assertThat(api.get(addresses, person.accessToken()).json().get("content")).hasSize(1);
		assertThat(read(addresses, person)).isZero();
		api.delete(addresses + "/" + id, person.accessToken());
		assertThat(api.get(addresses, person.accessToken()).json().get("content")).isEmpty();
	}

	@Test
	void aChangeThatFailsClearsNothing() {
		Person person = people.customer();
		read("/api/users/me", person);
		assertThat(api.put("/api/users/me", Map.of("firstName", " "), person.accessToken()).status()).isEqualTo(400);
		assertThat(read("/api/users/me", person)).isZero();
	}

	/** One look at the account, every time, so disabling staff never waits for a cache. */
	@Test
	void staffAreLookedUpOnEveryRequest() {
		Person manager = people.manager();
		read("/api/users/me", manager);
		assertThat(read("/api/users/me", manager)).isEqualTo(1);
	}

	@Test
	void aDisabledShopperStaysOutWhenRedisLosesTheEntry() {
		Person admin = people.admin();
		Person person = people.customer();
		api.put("/api/admin/users/" + person.id() + "/status", Map.of("enabled", false), admin.accessToken());
		assertThat(redis.delete("s:matessa:deny:" + person.id())).isTrue();
		assertThat(api.get("/api/users/me", person.accessToken()).status()).isEqualTo(401);
	}

	/** volatile-lru may remove what has a lifetime, so only what may be lost has one. */
	@Test
	void whatMustStayHasNoLifetimeAndWhatMayGoHasOne() {
		Person person = people.customer();
		read("/api/users/me", person);
		deniedAccounts.deny(person.id());
		assertThat(redis.getExpire("s:matessa:v1:me:" + person.id())).isPositive();
		assertThat(redis.getExpire("s:matessa:deny:" + person.id())).isBetween(960L, 1020L);
		deniedAccounts.allow(person.id());
	}

	@Test
	void everyCatalogReadIsFreeTheSecondTime() {
		Catalog catalog = catalog();
		for (String path : catalog.paths()) {
			assertThat(publicRead(path, 200)).as("first " + path).isPositive();
			assertThat(publicRead(path, 200)).as("second " + path).isZero();
		}
	}

	@Test
	void whatDoesNotExistIsRememberedToo() {
		for (String path : new String[] { "/api/products/1000000000000001", "/api/products/slug/no-such-blend",
				"/api/categories/1000000000000001", "/api/variants/1000000000000001", "/api/products/1000000000000001/images",
				"/api/products/1000000000000001/discounts", "/api/discounts/1000000000000001",
				"/api/products/1000000000000001/reviews", "/api/products/1000000000000001/reviews/summary" }) {
			publicRead(path, 404);
			assertThat(publicRead(path, 404)).as(path).isZero();
		}
	}

	@Test
	void aCatalogWriteIsSeenRightAfterItsCommit() {
		Catalog catalog = catalog();
		String product = "/api/products/" + catalog.product();
		publicRead(product, 200);
		Map<String, Object> body = Map.of("categoryId", catalog.category(), "name", "Renamed blend", "slug", catalog.slug(),
				"basePrice", 12);
		assertThat(api.put(product, body, catalog.staff()).status()).isEqualTo(200);
		assertThat(api.get(product, null).json().get("name").asString()).isEqualTo("Renamed blend");
		assertThat(api.get("/api/products/slug/" + catalog.slug(), null).json().get("name").asString()).isEqualTo("Renamed blend");
		assertThat(publicRead(product, 200)).isZero();
	}

	@Test
	void aDiscountWriteIsSeenRightAfterItsCommit() {
		Catalog catalog = catalog();
		String listed = "/api/products/" + catalog.product() + "/discounts";
		publicRead(listed, 200);
		Map<String, Object> body = new java.util.HashMap<>(Map.of("productId", catalog.product(), "type", "PERCENTAGE", "value", 10,
				"validFrom", "2026-01-01T00:00:00Z", "validTo", "2099-01-01T00:00:00Z"));
		long id = api.post("/api/discounts", body, catalog.staff()).json().get("id").asLong();
		String one = "/api/discounts/" + id;
		assertThat(api.get(listed, null).json()).hasSize(1);
		publicRead(one, 200);
		body.put("value", 20);
		api.put(one, body, catalog.staff());
		assertThat(api.get(one, null).json().get("value").decimalValue()).isEqualByComparingTo("20");
		assertThat(api.get(listed, null).json().get(0).get("value").decimalValue()).isEqualByComparingTo("20");
		assertThat(publicRead(one, 200)).isZero();
		assertThat(publicRead(listed, 200)).isZero();
	}

	@Test
	void aReviewIsSeenRightAfterItsCommit() {
		Catalog catalog = catalog();
		String summary = "/api/products/" + catalog.product() + "/reviews/summary";
		String list = "/api/products/" + catalog.product() + "/reviews";
		publicRead(summary, 200);
		publicRead(list, 200);
		long id = api.post(list, Map.of("rating", 4, "text", "Bright"), people.customer().accessToken()).json().get("id").asLong();
		assertThat(api.get(summary, null).json().get("reviewCount").asInt()).isEqualTo(1);
		assertThat(api.get(list, null).json().get("content")).hasSize(1);
		assertThat(publicRead(summary, 200)).isZero();
		api.delete("/api/reviews/" + id, catalog.staff());
		assertThat(api.get(summary, null).json().get("reviewCount").asInt()).isZero();
	}

	/** An order changes stock, not the catalog: the catalog part stays cached, only stock is read again. */
	@Test
	void stockIsCachedApartFromTheCatalog() {
		Catalog catalog = catalog();
		String variants = "/api/products/" + catalog.product() + "/variants";
		publicRead(variants, 200);
		long variant = api.get(variants, null).json().get(0).get("id").asLong();
		transaction.executeWithoutResult(status -> inventory.setLevel(variant, 42));
		int statements = sql.during(() -> assertThat(api.get(variants, null).json().get(0).get("stockQuantity").asInt()).isEqualTo(42));
		assertThat(statements).as("the stock only").isEqualTo(1);
		assertThat(redis.getExpire("s:matessa:v1:stock:" + variant)).isBetween(1L, 33L);
	}

	private Catalog catalog() {
		String staff = people.manager().accessToken();
		String slug = "p-" + java.util.UUID.randomUUID().toString().substring(0, 12);
		long category = api.post("/api/categories", Map.of("name", "Blends", "slug", "c-" + java.util.UUID.randomUUID(),
				"displayOrder", 0), staff).json().get("id").asLong();
		long product = api.post("/api/products", Map.of("categoryId", category, "name", "Blend", "slug", slug, "basePrice", 10,
				"stockQuantity", 3), staff).json().get("id").asLong();
		long variant = api.get("/api/products/" + product + "/variants", null).json().get(0).get("id").asLong();
		api.post("/api/products/" + product + "/images", Map.of("url", "https://cdn.example.com/blend.jpg", "displayOrder", 0), staff);
		return new Catalog(staff, category, product, variant, slug);
	}

	private record Catalog(String staff, long category, long product, long variant, String slug) {

		List<String> paths() {
			return List.of("/api/categories", "/api/categories/tree", "/api/categories/" + category,
					"/api/categories/" + category + "/children", "/api/products?categoryId=" + category, "/api/products",
					"/api/products?size=1000&sort=name,asc", "/api/products/" + product, "/api/products/slug/" + slug,
					"/api/products/" + product + "/variants", "/api/variants/" + variant, "/api/products/" + product + "/images",
					"/api/products/" + product + "/discounts", "/api/products/" + product + "/reviews?size=10&sort=createdAt,desc",
					"/api/products/" + product + "/reviews/summary");
		}

	}

	private int publicRead(String path, int status) {
		return sql.during(() -> assertThat(api.get(path, null).status()).as(path).isEqualTo(status));
	}

	private int read(String path, Person person) {
		return sql.during(() -> assertThat(api.get(path, person.accessToken()).status()).isEqualTo(200));
	}

}
