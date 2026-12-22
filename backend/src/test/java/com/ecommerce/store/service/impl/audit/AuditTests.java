package com.ecommerce.store.service.impl.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.contract.Contract;
import com.ecommerce.store.service.interfaces.audit.AuditService;

@IntegrationTest
class AuditTests {

	/** Staff writes proven below. A new one fails the first test until it is added here with its own test. */
	private static final Set<String> COVERED = Set.of("POST /api/admin/users", "PUT /api/admin/users/{}/status",
			"POST /api/categories", "PUT /api/categories/{}", "DELETE /api/categories/{}",
			"POST /api/products", "PUT /api/products/{}", "DELETE /api/products/{}",
			"POST /api/products/{}/variants", "PUT /api/variants/{}", "DELETE /api/variants/{}",
			// the Print on demand links: their audit rows are proven in FulfilmentSkuTests, where Qikink is on
			"PUT /api/variants/{}/fulfilment", "DELETE /api/variants/{}/fulfilment",
			"POST /api/products/{}/images", "POST /api/products/{}/images/upload", "PUT /api/images/{}", "DELETE /api/images/{}",
			"POST /api/discounts", "PUT /api/discounts/{}", "DELETE /api/discounts/{}",
			"POST /api/coupons", "PUT /api/coupons/{}", "DELETE /api/coupons/{}",
			"PUT /api/orders/{}/status", "PUT /api/orders/{}/shipping",
			"PATCH /api/contact/{}/status");

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private AuditService audit;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping mappings;

	@Test
	void everyStaffWriteIsCoveredHere() {
		Map<String, String> access = new HashMap<>();
		Contract.load().endpoints().forEach(e -> access.put(e.method() + " " + e.shape(), e.access()));
		Set<String> served = new TreeSet<>();
		mappings.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().forEach(path -> info.getMethodsCondition()
			.getMethods().forEach(method -> served.add(method + " " + Contract.shapeOf(path)))));
		served.removeIf(endpoint -> endpoint.startsWith("GET ") || !Set.of("staff", "admin").contains(access.getOrDefault(endpoint, "")));
		assertThat(served).isEqualTo(new TreeSet<>(COVERED));
	}

	@Test
	void creatingStaffIsRecorded() {
		Person admin = people.admin();
		String password = People.password();
		Answer answer = api.post("/api/admin/users", Map.of("email", People.email(), "password", password, "firstName", "Dev",
				"lastName", "Nair"), admin.accessToken());
		Map<String, Object> entry = only("STAFF_CREATED", answer.json().get("id").asLong());
		assertThat(entry).containsEntry("actor_id", admin.id()).containsEntry("entity", "user").containsEntry("before", null);
		assertThat(entry.get("actor_roles").toString()).contains("ADMIN");
		assertThat(entry.get("client_ip").toString()).startsWith("10.");
		assertThat(entry.get("request_id")).isEqualTo(answer.headers().firstValue("X-Request-Id").orElseThrow());
		assertThat(entry.get("after").toString()).contains("\"lastName\"").doesNotContain(password).doesNotContainIgnoringCase("hash");
	}

	@Test
	void changingAStatusIsRecordedWithBeforeAndAfter() {
		Person admin = people.admin();
		Person customer = people.customer();
		status(admin, customer.id(), false);
		Map<String, Object> disabled = only("ACCOUNT_DISABLED", customer.id());
		assertThat(disabled.get("before").toString()).contains("\"enabled\": true");
		assertThat(disabled.get("after").toString()).contains("\"enabled\": false");
		status(admin, customer.id(), true);
		only("ACCOUNT_ENABLED", customer.id());
	}

	@Test
	void categoryWritesAreRecordedWithBeforeAndAfter() {
		Person manager = people.manager();
		Map<String, Object> body = new java.util.HashMap<>(Map.of("name", "Gourds", "slug", "g-" + java.util.UUID.randomUUID(),
				"displayOrder", 0));
		long id = api.post("/api/categories", body, manager.accessToken()).json().get("id").asLong();
		Map<String, Object> created = only("CATEGORY_CREATED", id);
		assertThat(created).containsEntry("actor_id", manager.id()).containsEntry("entity", "category").containsEntry("before", null);
		body.put("name", "Gourds and cups");
		api.put("/api/categories/" + id, body, manager.accessToken());
		Map<String, Object> updated = only("CATEGORY_UPDATED", id);
		assertThat(updated.get("before").toString()).contains("\"Gourds\"");
		assertThat(updated.get("after").toString()).contains("\"Gourds and cups\"");
		api.delete("/api/categories/" + id, manager.accessToken());
		assertThat(only("CATEGORY_DELETED", id).get("after").toString()).contains("\"active\": false");
	}

	@Test
	void productAndVariantWritesAreRecorded() {
		Person manager = people.manager();
		String token = manager.accessToken();
		long category = api.post("/api/categories", Map.of("name", "Tins", "slug", "t-" + java.util.UUID.randomUUID(), "displayOrder", 0),
				token).json().get("id").asLong();
		Map<String, Object> product = new java.util.HashMap<>(Map.of("categoryId", category, "name", "Tin", "slug",
				"p-" + java.util.UUID.randomUUID(), "basePrice", 10));
		long id = api.post("/api/products", product, token).json().get("id").asLong();
		assertThat(only("PRODUCT_CREATED", id)).containsEntry("actor_id", manager.id()).containsEntry("entity", "product");
		product.put("name", "Big tin");
		api.put("/api/products/" + id, product, token);
		assertThat(only("PRODUCT_UPDATED", id).get("after").toString()).contains("\"Big tin\"");

		Map<String, Object> variant = new java.util.HashMap<>(Map.of("size", "1kg", "stockQuantity", 3));
		long variantId = api.post("/api/products/" + id + "/variants", variant, token).json().get("id").asLong();
		only("VARIANT_CREATED", variantId);
		variant.put("stockQuantity", 5);
		api.put("/api/variants/" + variantId, variant, token);
		assertThat(only("VARIANT_UPDATED", variantId).get("after").toString()).contains("\"stockQuantity\": 5");
		api.delete("/api/variants/" + variantId, token);
		only("VARIANT_DELETED", variantId);
		api.delete("/api/products/" + id, token);
		only("PRODUCT_DELETED", id);
	}

	@Test
	void imageWritesAreRecorded() {
		Person manager = people.manager();
		String token = manager.accessToken();
		long category = api.post("/api/categories", Map.of("name", "Gourds", "slug", "g-" + java.util.UUID.randomUUID(), "displayOrder", 0),
				token).json().get("id").asLong();
		long product = api.post("/api/products", Map.of("categoryId", category, "name", "Gourd", "slug", "p-" + java.util.UUID.randomUUID(),
				"basePrice", 10), token).json().get("id").asLong();
		Map<String, Object> image = new java.util.HashMap<>(Map.of("url", "https://cdn.example.com/g.jpg", "displayOrder", 0));
		long id = api.post("/api/products/" + product + "/images", image, token).json().get("id").asLong();
		assertThat(only("IMAGE_CREATED", id)).containsEntry("actor_id", manager.id()).containsEntry("entity", "image");
		image.put("altText", "A gourd");
		api.put("/api/images/" + id, image, token);
		assertThat(only("IMAGE_UPDATED", id).get("after").toString()).contains("A gourd");
		api.delete("/api/images/" + id, token);
		assertThat(only("IMAGE_DELETED", id)).containsEntry("after", null);
	}

	@Test
	void discountWritesAreRecorded() {
		Person manager = people.manager();
		String token = manager.accessToken();
		long category = api.post("/api/categories", Map.of("name", "Sale", "slug", "s-" + java.util.UUID.randomUUID(), "displayOrder", 0),
				token).json().get("id").asLong();
		Map<String, Object> discount = new java.util.HashMap<>(Map.of("categoryId", category, "type", "PERCENTAGE", "value", 10,
				"validFrom", "2026-01-01T00:00:00Z", "validTo", "2027-01-01T00:00:00Z"));
		long id = api.post("/api/discounts", discount, token).json().get("id").asLong();
		assertThat(only("DISCOUNT_CREATED", id)).containsEntry("actor_id", manager.id()).containsEntry("entity", "discount");
		discount.put("value", 15);
		api.put("/api/discounts/" + id, discount, token);
		assertThat(only("DISCOUNT_UPDATED", id).get("after").toString()).contains("15.00");
		api.delete("/api/discounts/" + id, token);
		assertThat(only("DISCOUNT_DELETED", id)).containsEntry("after", null);
	}

	@Test
	void whatIsRefusedLeavesNoEntry() {
		Person admin = people.admin();
		status(admin, admin.id(), false);
		Person customer = people.customer();
		status(people.manager(), customer.id(), false);
		api.post("/api/admin/users", Map.of("email", customer.email(), "password", People.password(), "firstName", "A",
				"lastName", "B"), admin.accessToken());
		assertThat(entries("ACCOUNT_DISABLED", admin.id())).isEmpty();
		assertThat(entries("ACCOUNT_DISABLED", customer.id())).isEmpty();
		assertThat(jdbc.sql("select count(*) from audit_entries where action = 'STAFF_CREATED' and actor_id = ?")
			.param(admin.id()).query(Integer.class).single()).isZero();
	}

	@Test
	void staffSignInsAreRecordedAndCustomersAreNot() {
		Person manager = people.manager();
		assertThat(entries("SIGN_IN", manager.id())).hasSize(1);
		login(manager.email(), People.password());
		assertThat(entries("SIGN_IN_FAILED", manager.id())).hasSize(1);
		jdbc.sql("update users set enabled = false where id = ?").param(manager.id()).update();
		login(manager.email(), manager.password());
		assertThat(entries("SIGN_IN_FAILED", manager.id())).as("right password, disabled account").hasSize(2);

		Person customer = people.customer();
		login(customer.email(), People.password());
		assertThat(entries("SIGN_IN", customer.id())).isEmpty();
		assertThat(entries("SIGN_IN_FAILED", customer.id())).isEmpty();
	}

	@Test
	void anEntryNeedsTheTransactionOfItsChange() {
		assertThatExceptionOfType(IllegalTransactionStateException.class)
			.isThrownBy(() -> audit.record("X", "user", 1L, null, null));
	}

	private void status(Person by, long id, boolean enabled) {
		api.put("/api/admin/users/" + id + "/status", Map.of("enabled", enabled), by.accessToken());
	}

	private void login(String email, String password) {
		api.post("/api/auth/login", Map.of("email", email, "password", password), null);
	}

	private Map<String, Object> only(String action, long entityId) {
		List<Map<String, Object>> found = entries(action, entityId);
		assertThat(found).hasSize(1);
		return found.getFirst();
	}

	private List<Map<String, Object>> entries(String action, long entityId) {
		return jdbc.sql("select * from audit_entries where action = ? and entity_id = ?")
			.params(action, Long.toString(entityId))
			.query()
			.listOfRows();
	}

}
