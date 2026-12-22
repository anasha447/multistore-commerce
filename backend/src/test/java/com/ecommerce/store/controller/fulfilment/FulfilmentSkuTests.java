package com.ecommerce.store.controller.fulfilment;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.FakeQikink;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.config.fulfilment.Qikink;
import com.ecommerce.store.controller.catalog.CategoryTestsSupport;
import com.ecommerce.store.controller.catalog.ProductTests;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;
import com.ecommerce.store.controller.order.CheckoutTests;
import com.ecommerce.store.model.BaseEntity;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/** The console's Print on demand page: an admin links variants to Qikink SKUs, no restart (ADR-0024). */
@IntegrationTest
@Import(FakeQikink.Configuration.class)
@TestPropertySource(properties = { "store.id=adventure", "store.qikink.enabled=true", "store.qikink.client-id=test",
		"store.qikink.client-secret=test", "store.qikink.skus=QKT-IMPORT=plain:MRnHs-Bk-L,QKT-NOBODY=QK-NONE" })
class FulfilmentSkuTests {

	private static final String PRODUCTS = "/api/fulfilment/products";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private FakeQikink qikink;

	@Test
	void aLinkSavedInTheConsoleCountsForTheNextOrderAndUnlinkingStopsIt() {
		String admin = people.admin().accessToken();
		String staff = people.manager().accessToken();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 799, 10));

		Answer linked = api.put(link(variant), Map.of("qikinkSku", " MRnHs-Bk-L "), admin);
		assertThat(linked.status()).as(linked.text()).isEqualTo(200);
		assertShape(linked.json(), "FulfilmentVariantResponse");
		assertThat(linked.json().get("qikinkSku").asString()).isEqualTo("MRnHs-Bk-L");
		assertThat(linked.json().get("plain").asBoolean()).isFalse();

		String reference = paid(variant, staff);
		Qikink.NewOrder sent = await(() -> qikink.order(reference));
		assertThat(sent.lines()).singleElement().satisfies(line -> {
			assertThat(line.sku()).isEqualTo("MRnHs-Bk-L");
			assertThat(line.plain()).isFalse();
		});

		assertThat(api.delete(link(variant), admin).status()).isEqualTo(204);
		assertThat(api.delete(link(variant), admin).status()).as("unlinking twice is fine").isEqualTo(204);
		String later = paid(variant, staff);
		pause();
		assertThat(qikink.order(later)).as("shipped by us now").isEmpty();
		assertThat(audits("FULFILMENT_LINKED", variant)).isEqualTo(1);
		assertThat(audits("FULFILMENT_UNLINKED", variant)).isEqualTo(1);
	}

	@Test
	void theProductPageCountsLinkedVariantsAndKeepsWhatNeedsLinking() {
		String admin = people.admin().accessToken();
		String name = "Ridge Tee " + UUID.randomUUID();
		long product = product(admin, name);
		long black = variant(admin, product, "L", "Black");
		long sand = variant(admin, product, "L", "Sand");
		api.put(link(black), Map.of("qikinkSku", "RT-Bk-L", "plain", true), admin);

		String unique = name.substring(10);
		JsonNode page = api.get(PRODUCTS + "?search=" + unique, admin).json();
		assertShape(page, "Page<FulfilmentProductResponse>");
		JsonNode row = page.get("content").get(0);
		assertThat(page.get("page").get("totalElements").asLong()).isEqualTo(1);
		assertThat(row.get("productId").asLong()).isEqualTo(product);
		assertThat(row.get("name").asString()).isEqualTo(name);
		assertThat(row.get("variants").asInt()).as("the default variant is not counted once there are variations").isEqualTo(2);
		assertThat(row.get("linked").asInt()).isEqualTo(1);
		assertThat(found(admin, "complete=false&search=" + unique)).isTrue();
		assertThat(found(admin, "complete=true&search=" + unique)).isFalse();

		JsonNode variants = api.get(PRODUCTS + "/" + product, admin).json();
		assertShape(variants, "List<FulfilmentVariantResponse>");
		assertThat(variants).hasSize(2);
		assertThat(variants.get(0).get("variantId").asLong()).isEqualTo(black);
		assertThat(variants.get(0).get("qikinkSku").asString()).isEqualTo("RT-Bk-L");
		assertThat(variants.get(0).get("plain").asBoolean()).isTrue();
		assertThat(variants.get(1).get("qikinkSku").isNull()).isTrue();

		api.put(link(sand), Map.of("qikinkSku", "RT-Sd-L"), admin);
		assertThat(found(admin, "complete=true&search=" + unique)).isTrue();
		assertThat(found(admin, "complete=false&search=" + unique)).isFalse();
		assertThat(found(admin, "search=rt-sd-l")).as("found by Qikink's SKU too").isTrue();
	}

	@Test
	void wrongInputIsRefused() {
		String admin = people.admin().accessToken();
		long variant = Shop.variantOf(api, Shop.product(api, admin, 500, 1));
		assertThat(api.put(link(variant), Map.of("qikinkSku", " "), admin).status()).isEqualTo(400);
		assertThat(api.put(link(variant), Map.of("qikinkSku", "two words"), admin).status()).isEqualTo(400);
		assertThat(api.put(link(variant), Map.of("qikinkSku", "x".repeat(61)), admin).status()).isEqualTo(400);
		assertThat(api.put(link(BaseEntity.newId()), Map.of("qikinkSku", "QK-1"), admin).status()).isEqualTo(404);
		assertThat(api.delete(link(BaseEntity.newId()), admin).status()).isEqualTo(404);
		assertThat(api.get(PRODUCTS + "/" + BaseEntity.newId(), admin).status()).isEqualTo(404);
		assertThat(api.get(PRODUCTS + "?sort=id", admin).status()).isEqualTo(400);
	}

	@Test
	void onlyAnAdminLinks() {
		long variant = Shop.variantOf(api, Shop.product(api, people.admin().accessToken(), 500, 1));
		Map<String, Object> body = Map.of("qikinkSku", "QK-1");
		assertThat(api.put(link(variant), body, people.manager().accessToken()).status()).isEqualTo(403);
		assertThat(api.put(link(variant), body, people.customer().accessToken()).status()).isEqualTo(403);
		assertThat(api.get(PRODUCTS, people.manager().accessToken()).status()).isEqualTo(403);
	}

	private boolean found(String admin, String query) {
		JsonNode content = api.get(PRODUCTS + "?" + query, admin).json().get("content");
		return content.size() > 0;
	}

	private String paid(long variant, String staff) {
		String buyer = people.customer().accessToken();
		Shop.add(api, buyer, variant, 1);
		JsonNode order = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer).json();
		api.put("/api/orders/" + order.get("id").asLong() + "/status", Map.of("status", "PAID"), staff);
		return order.get("orderNumber").asString().replace('-', '_');
	}

	private long product(String admin, String name) {
		long category = CategoryTestsSupport.create(api, admin, null);
		return api.post(ProductTests.PATH, ProductTests.body(category, name, ProductTests.slug(), "999", 0), admin).json().get("id").asLong();
	}

	private long variant(String admin, long product, String size, String color) {
		Map<String, Object> body = new HashMap<>();
		body.put("size", size);
		body.put("color", color);
		body.put("stockQuantity", 5);
		return api.post(ProductTests.PATH + "/" + product + "/variants", body, admin).json().get("id").asLong();
	}

	private int audits(String action, long variant) {
		return jdbc.sql("select count(*) from audit_entries where action = ? and entity_id = ?")
			.params(action, String.valueOf(variant))
			.query(Integer.class)
			.single();
	}

	private static String link(long variant) {
		return "/api/variants/" + variant + "/fulfilment";
	}

	private static <T> T await(Supplier<Optional<T>> what) {
		Instant end = Instant.now().plus(Duration.ofSeconds(10));
		while (Instant.now().isBefore(end)) {
			Optional<T> found = what.get();
			if (found.isPresent()) {
				return found.get();
			}
			pause(50);
		}
		throw new AssertionError("Not there after 10 seconds");
	}

	private static void pause() {
		pause(500);
	}

	private static void pause(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

}
