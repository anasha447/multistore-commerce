package com.ecommerce.store.controller.catalog;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
class CategoryTests {

	private static final String PATH = "/api/categories";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void createsReadsChangesAndDeactivates() {
		String staff = people.manager().accessToken();
		Answer created = api.post(PATH, body(null, "Yerba Mate", slug(), 3), staff);
		assertThat(created.status()).isEqualTo(201);
		assertShape(created.json(), "CategoryResponse");
		long id = created.json().get("id").asLong();
		assertThat(created.json().get("active").asBoolean()).isTrue();
		assertThat(created.json().get("children")).isEmpty();
		assertThat(created.json().get("parentId").isNull()).isTrue();

		Answer changed = api.put(PATH + "/" + id, body(null, "Yerba Mate Blends", slug(), 1), staff);
		assertThat(changed.status()).isEqualTo(200);
		assertThat(changed.json().get("name").asString()).isEqualTo("Yerba Mate Blends");

		assertThat(api.delete(PATH + "/" + id, staff).status()).isEqualTo(204);
		assertThat(ids(api.get(PATH, null).json())).doesNotContain(id);
		Answer inactive = api.get(PATH + "/" + id, null);
		assertThat(inactive.status()).as("found although inactive").isEqualTo(200);
		assertThat(inactive.json().get("active").asBoolean()).isFalse();

		Answer saved = api.put(PATH + "/" + id, body(null, "Yerba Mate Blends", slug(), 1), staff);
		assertThat(saved.json().get("active").asBoolean()).as("saving makes it active again").isTrue();
		assertThat(ids(api.get(PATH, null).json())).contains(id);
	}

	@Test
	void listsAreActiveOnlyByDisplayOrderThenName() {
		String staff = people.manager().accessToken();
		long top = create(staff, null, "Top", 0);
		long b = create(staff, top, "Bravo", 1);
		long a = create(staff, top, "Alpha", 1);
		long first = create(staff, top, "Zulu", 0);
		long gone = create(staff, top, "Gone", 0);
		api.delete(PATH + "/" + gone, staff);

		assertThat(ids(api.get(PATH + "/" + top + "/children", null).json())).containsExactly(first, a, b);
		assertThat(ids(api.get(PATH, null).json())).contains(top).doesNotContain(a, b, first);
		api.get(PATH, null).json().forEach(category -> assertThat(category.get("children")).isEmpty());
	}

	@Test
	void theTreeNestsAnyDepth() {
		String staff = people.manager().accessToken();
		long root = create(staff, null, "Root", 0);
		long middle = create(staff, root, "Middle", 0);
		long leaf = create(staff, middle, "Leaf", 0);
		JsonNode tree = api.get(PATH + "/tree", null).json();
		assertShape(tree, "List<CategoryResponse>");
		JsonNode rootNode = find(tree, root);
		JsonNode middleNode = find(rootNode.get("children"), middle);
		assertThat(ids(middleNode.get("children"))).containsExactly(leaf);
	}

	@Test
	void aSlugIsUnique() {
		String staff = people.manager().accessToken();
		String slug = slug();
		create(staff, null, "One", 0, slug);
		Answer second = api.post(PATH, body(null, "Two", slug, 0), staff);
		assertThat(second.status()).isEqualTo(409);
		assertThat(second.message()).isEqualTo("Category slug already exists: " + slug);
	}

	@Test
	void theSameSlugAtOnceMakesOneCategory() throws Exception {
		String staff = people.manager().accessToken();
		String slug = slug();
		CountDownLatch go = new CountDownLatch(1);
		try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
			List<Future<Integer>> answers = new ArrayList<>();
			for (int i = 0; i < 8; i++) {
				answers.add(pool.submit(() -> {
					go.await();
					return api.post(PATH, body(null, "Same", slug, 0), staff).status();
				}));
			}
			go.countDown();
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> answer : answers) {
				statuses.add(answer.get());
			}
			assertThat(statuses).containsOnly(201, 409).filteredOn(status -> status == 201).hasSize(1);
		}
	}

	@Test
	void theParentMustExistAndNoLoopIsAllowed() {
		String staff = people.manager().accessToken();
		Answer orphan = api.post(PATH, body(1_000_000_000_000_001L, "Orphan", slug(), 0), staff);
		assertThat(orphan.status()).isEqualTo(400);
		assertThat(orphan.message()).isEqualTo("Parent category not found: 1000000000000001");

		long a = create(staff, null, "A", 0);
		long b = create(staff, a, "B", 0);
		long c = create(staff, b, "C", 0);
		Answer self = api.put(PATH + "/" + a, body(a, "A", slug(), 0), staff);
		assertThat(self.status()).isEqualTo(400);
		assertThat(self.message()).isEqualTo("A category cannot be its own parent");
		Answer loop = api.put(PATH + "/" + a, body(c, "A", slug(), 0), staff);
		assertThat(loop.status()).isEqualTo(400);
		assertThat(loop.message()).isEqualTo("A category cannot be placed under one of its own subcategories");
		assertThat(api.get(PATH + "/" + a, null).json().get("parentId").isNull()).as("unchanged").isTrue();
	}

	@Test
	void twoMovesAtOnceCannotCloseALoop() throws Exception {
		String staff = people.manager().accessToken();
		long a = create(staff, null, "A", 0);
		long b = create(staff, null, "B", 0);
		CountDownLatch go = new CountDownLatch(1);
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			Future<Integer> aUnderB = pool.submit(() -> {
				go.await();
				return api.put(PATH + "/" + a, body(b, "A", slug(), 0), staff).status();
			});
			Future<Integer> bUnderA = pool.submit(() -> {
				go.await();
				return api.put(PATH + "/" + b, body(a, "B", slug(), 0), staff).status();
			});
			go.countDown();
			assertThat(List.of(aUnderB.get(), bUnderA.get())).containsExactlyInAnyOrder(200, 400);
		}
	}

	@Test
	void unknownCategoriesAreNotFound() {
		assertThat(api.get(PATH + "/1000000000000001", null).status()).isEqualTo(404);
		assertThat(api.get(PATH + "/1000000000000001/children", null).status()).isEqualTo(404);
		String staff = people.manager().accessToken();
		assertThat(api.put(PATH + "/1000000000000001", body(null, "X", slug(), 0), staff).status()).isEqualTo(404);
		assertThat(api.delete(PATH + "/1000000000000001", staff).status()).isEqualTo(404);
	}

	@Test
	void fieldsAreChecked() {
		String staff = people.manager().accessToken();
		Answer blank = api.post(PATH, body(null, "", "", 0), staff);
		assertThat(blank.status()).isEqualTo(400);
		assertThat(blank.json().get("fieldErrors").propertyNames()).contains("name", "slug");
		Answer tooLong = api.post(PATH, body(null, "x".repeat(256), slug(), 0), staff);
		assertThat(tooLong.status()).isEqualTo(400);
	}

	private long create(String token, Long parentId, String name, int order) {
		return create(token, parentId, name, order, slug());
	}

	private long create(String token, Long parentId, String name, int order, String slug) {
		Answer answer = api.post(PATH, body(parentId, name, slug, order), token);
		assertThat(answer.status()).as(answer.text()).isEqualTo(201);
		return answer.json().get("id").asLong();
	}

	static Map<String, Object> body(Long parentId, String name, String slug, int order) {
		Map<String, Object> body = new HashMap<>();
		body.put("parentId", parentId);
		body.put("name", name);
		body.put("slug", slug);
		body.put("description", "Leaves and blends");
		body.put("displayOrder", order);
		return body;
	}

	static String slug() {
		return "c-" + UUID.randomUUID().toString().substring(0, 12);
	}

	private static List<Long> ids(JsonNode list) {
		List<Long> ids = new ArrayList<>();
		list.forEach(node -> ids.add(node.get("id").asLong()));
		return ids;
	}

	private static JsonNode find(JsonNode list, long id) {
		for (JsonNode node : list) {
			if (node.get("id").asLong() == id) {
				return node;
			}
		}
		throw new AssertionError("no category " + id);
	}

}
