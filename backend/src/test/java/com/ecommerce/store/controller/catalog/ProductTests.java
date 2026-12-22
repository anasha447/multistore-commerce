package com.ecommerce.store.controller.catalog;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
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

@IntegrationTest
public class ProductTests {

	public static final String PATH = "/api/products";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void createMakesTheDefaultVariantWithItsStock() {
		String staff = people.manager().accessToken();
		Answer created = api.post(PATH, body(category(staff), "Venom Atlas Helmet", slug(), "1499.5", 7), staff);
		assertThat(created.status()).as(created.text()).isEqualTo(201);
		assertShape(created.json(), "ProductResponse");
		assertThat(created.json().get("basePrice").decimalValue()).isEqualByComparingTo("1499.50");
		assertThat(created.json().get("active").asBoolean()).isTrue();
		assertThat(created.json().get("createdAt").isNull()).isFalse();

		JsonNode variants = api.get(PATH + "/" + created.json().get("id").asLong() + "/variants", null).json();
		assertShape(variants, "List<ProductVariantResponse>");
		assertThat(variants).hasSize(1);
		JsonNode own = variants.get(0);
		assertThat(own.get("defaultVariant").asBoolean()).isTrue();
		assertThat(own.get("stockQuantity").asInt()).isEqualTo(7);
		assertThat(own.get("sku").asString()).matches("VAH-\\d{2,}");
		assertThat(own.get("size").isNull()).isTrue();
		assertThat(own.get("listPrice").decimalValue()).isEqualByComparingTo("1499.50");
		assertThat(own.get("effectivePrice").decimalValue()).isEqualByComparingTo("1499.50");
	}

	@Test
	void withoutStockQuantityTheStockIsZero() {
		String staff = people.manager().accessToken();
		Map<String, Object> body = body(category(staff), "Gourd", slug(), "10", null);
		long id = api.post(PATH, body, staff).json().get("id").asLong();
		assertThat(api.get(PATH + "/" + id + "/variants", null).json().get(0).get("stockQuantity").asInt()).isZero();
	}

	@Test
	void listsActiveProductsNewestFirstForExactlyOneCategory() {
		String staff = people.manager().accessToken();
		long category = category(staff);
		long child = CategoryTestsSupport.create(api, staff, category);
		long first = create(staff, category, "First");
		long second = create(staff, category, "Second");
		long third = create(staff, category, "Third");
		create(staff, child, "In the child category");
		api.delete(PATH + "/" + second, staff);

		Answer page = api.get(PATH + "?categoryId=" + category, null);
		assertShape(page.json(), "Page<ProductResponse>");
		assertThat(ids(page.json().get("content"))).containsExactly(third, first);
		assertThat(ids(api.get(PATH + "?categoryId=" + category + "&sort=name,asc", null).json().get("content")))
			.containsExactly(first, third);
		assertThat(api.get(PATH + "?sort=id", null).status()).isEqualTo(400);

		List<Long> everything = ids(api.get(PATH + "?size=2000", null).json().get("content"));
		assertThat(everything).contains(third, first).doesNotContain(second);
		assertThat(everything.indexOf(third)).as("newest first without a sort").isLessThan(everything.indexOf(first));
	}

	@Test
	void withSubcategoriesTheListHoldsTheWholeBranch() {
		String staff = people.manager().accessToken();
		long category = category(staff);
		long child = CategoryTestsSupport.create(api, staff, category);
		long grandchild = CategoryTestsSupport.create(api, staff, child);
		long top = create(staff, category, "Top");
		long middle = create(staff, child, "Middle");
		long deep = create(staff, grandchild, "Deep");
		long gone = create(staff, child, "Gone");
		api.delete(PATH + "/" + gone, staff);
		String branch = PATH + "?includeSubcategories=true&categoryId=";

		Answer page = api.get(branch + category, null);
		assertShape(page.json(), "Page<ProductResponse>");
		assertThat(ids(page.json().get("content"))).containsExactly(deep, middle, top);
		assertThat(page.json().get("page").get("totalElements").asLong()).isEqualTo(3);
		assertThat(ids(api.get(branch + child, null).json().get("content"))).as("from the middle down").containsExactly(deep, middle);
		assertThat(ids(api.get(PATH + "?categoryId=" + category, null).json().get("content"))).as("without the flag: exactly one")
			.containsExactly(top);
		assertThat(ids(api.get(branch + category + "&includeInactive=true", staff).json().get("content"))).as("staff, inactive too")
			.containsExactly(gone, deep, middle, top);

		api.delete("/api/categories/" + grandchild, staff);
		assertThat(ids(api.get(branch + category, null).json().get("content"))).as("an inactive subcategory is left out")
			.containsExactly(middle, top);
	}

	@Test
	void staffCanListInactiveProductsAndNobodyElseCan() {
		String staff = people.manager().accessToken();
		long category = category(staff);
		long kept = create(staff, category, "Kept");
		long hidden = create(staff, category, "Hidden");
		api.delete(PATH + "/" + hidden, staff);
		String all = PATH + "?includeInactive=true&categoryId=" + category;

		Answer staffList = api.get(all, staff);
		assertShape(staffList.json(), "Page<ProductResponse>");
		assertThat(ids(staffList.json().get("content"))).containsExactly(hidden, kept);
		assertThat(staffList.json().get("content").get(0).get("active").asBoolean()).isFalse();

		assertThat(ids(api.get(all, null).json().get("content"))).as("anonymous: the flag is ignored").containsExactly(kept);
		assertThat(ids(api.get(all, people.customer().accessToken()).json().get("content"))).as("customer").containsExactly(kept);
		assertThat(ids(api.get(PATH + "?categoryId=" + category, staff).json().get("content"))).as("staff without the flag")
			.containsExactly(kept);

		api.put(PATH + "/" + hidden, body(category, "Hidden", api.get(PATH + "/" + hidden, null).json().get("slug").asString(), "5", 1), staff);
		assertThat(ids(api.get(PATH + "?categoryId=" + category, null).json().get("content"))).as("saving reactivates")
			.containsExactly(hidden, kept);
	}

	@Test
	void anInactiveProductIsStillFoundByIdAndSlug() {
		String staff = people.manager().accessToken();
		String slug = slug();
		long id = api.post(PATH, body(category(staff), "Old Blend", slug, "5", 1), staff).json().get("id").asLong();
		assertThat(api.delete(PATH + "/" + id, staff).status()).isEqualTo(204);
		assertThat(api.get(PATH + "/" + id, null).json().get("active").asBoolean()).isFalse();
		assertThat(api.get(PATH + "/slug/" + slug, null).json().get("active").asBoolean()).isFalse();

		Answer saved = api.put(PATH + "/" + id, body(category(staff), "Old Blend", slug, "6", 99), staff);
		assertThat(saved.json().get("active").asBoolean()).as("saving makes it active again").isTrue();
		assertThat(api.get(PATH + "/" + id + "/variants", null).json().get(0).get("stockQuantity").asInt())
			.as("stockQuantity matters on create only").isEqualTo(1);
	}

	@Test
	void slugAndCategoryAreChecked() {
		String staff = people.manager().accessToken();
		long category = category(staff);
		String slug = slug();
		api.post(PATH, body(category, "One", slug, "5", 0), staff);
		Answer taken = api.post(PATH, body(category, "Two", slug, "5", 0), staff);
		assertThat(taken.status()).isEqualTo(409);
		assertThat(taken.message()).isEqualTo("Product slug already exists: " + slug);
		Answer noCategory = api.post(PATH, body(1_000_000_000_000_001L, "Three", slug(), "5", 0), staff);
		assertThat(noCategory.status()).isEqualTo(400);
		assertThat(noCategory.message()).isEqualTo("Category not found: 1000000000000001");
		Answer negative = api.post(PATH, body(category, "Four", slug(), "-1", 0), staff);
		assertThat(negative.status()).isEqualTo(400);
		assertThat(negative.json().get("fieldErrors").propertyNames()).contains("basePrice");
	}

	@Test
	void unknownProductsAreNotFound() {
		assertThat(api.get(PATH + "/1000000000000001", null).status()).isEqualTo(404);
		assertThat(api.get(PATH + "/slug/no-such-product", null).status()).isEqualTo(404);
		assertThat(api.get(PATH + "/1000000000000001/variants", null).status()).isEqualTo(404);
	}

	long create(String staff, long category, String name) {
		Answer answer = api.post(PATH, body(category, name, slug(), "10", 3), staff);
		assertThat(answer.status()).as(answer.text()).isEqualTo(201);
		return answer.json().get("id").asLong();
	}

	long category(String staff) {
		return CategoryTestsSupport.create(api, staff, null);
	}

	public static Map<String, Object> body(long categoryId, String name, String slug, String price, Integer stock) {
		Map<String, Object> body = new HashMap<>();
		body.put("categoryId", categoryId);
		body.put("name", name);
		body.put("slug", slug);
		body.put("description", "Smooth and earthy");
		body.put("basePrice", new BigDecimal(price));
		body.put("brand", "Matessa");
		body.put("stockQuantity", stock);
		return body;
	}

	public static String slug() {
		return "p-" + UUID.randomUUID().toString().substring(0, 12);
	}

	public static List<Long> ids(JsonNode list) {
		List<Long> ids = new ArrayList<>();
		list.forEach(node -> ids.add(node.get("id").asLong()));
		return ids;
	}

}
