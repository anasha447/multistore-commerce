package com.ecommerce.store.controller.engagement;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;

@IntegrationTest
class ReviewTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void customersReviewOnceAndTheSummaryAveragesToTwoDecimals() {
		long product = product();
		String path = "/api/products/" + product + "/reviews";
		JsonNode empty = api.get(path + "/summary", null).json();
		assertShape(empty, "ReviewSummaryResponse");
		assertThat(empty.get("averageRating").asDouble()).isZero();

		Person mira = people.customer();
		Answer first = api.post(path, Map.of("rating", 5, "text", "Smooth and bright"), mira.accessToken());
		assertThat(first.status()).isEqualTo(201);
		assertShape(first.json(), "ReviewResponse");
		assertThat(first.json().get("userId").asLong()).isEqualTo(mira.id());
		api.post(path, Map.of("rating", 4), people.customer().accessToken());
		api.post(path, Map.of("rating", 4), people.customer().accessToken());

		Answer again = api.post(path, Map.of("rating", 1), mira.accessToken());
		assertThat(again.status()).isEqualTo(409);
		assertThat(again.message()).isEqualTo("You have already reviewed this product");

		JsonNode summary = api.get(path + "/summary", null).json();
		assertThat(summary.get("reviewCount").asLong()).isEqualTo(3);
		assertThat(summary.get("averageRating").asDouble()).isEqualTo(4.33);

		JsonNode page = api.get(path + "?size=10&sort=createdAt,desc", null).json();
		assertShape(page, "Page<ReviewResponse>");
		assertThat(page.get("content")).hasSize(3);
		assertThat(page.get("content").get(2).get("id").asLong()).as("newest first when asked").isEqualTo(first.json().get("id").asLong());
		assertThat(api.get(path + "?sort=userId", null).status()).isEqualTo(400);
	}

	@Test
	void onlyTheAuthorEditsAndTheAuthorOrStaffDelete() {
		long product = product();
		String path = "/api/products/" + product + "/reviews";
		Person author = people.customer();
		long id = api.post(path, Map.of("rating", 2, "text", "Too bitter"), author.accessToken()).json().get("id").asLong();
		String stranger = people.customer().accessToken();

		assertThat(api.put("/api/reviews/" + id, Map.of("rating", 5), stranger).status()).isEqualTo(404);
		assertThat(api.delete("/api/reviews/" + id, stranger).status()).isEqualTo(404);
		JsonNode edited = api.put("/api/reviews/" + id, Map.of("rating", 3, "text", "Better cold"), author.accessToken()).json();
		assertThat(edited.get("rating").asInt()).isEqualTo(3);
		assertThat(edited.get("text").asString()).isEqualTo("Better cold");
		assertThat(api.put("/api/reviews/" + id, Map.of("rating", 6), author.accessToken()).status()).isEqualTo(400);

		assertThat(api.delete("/api/reviews/" + id, people.manager().accessToken()).status()).isEqualTo(204);
		assertThat(api.get(path + "/summary", null).json().get("reviewCount").asLong()).isZero();
		long mine = api.post(path, Map.of("rating", 4), author.accessToken()).json().get("id").asLong();
		assertThat(api.delete("/api/reviews/" + mine, author.accessToken()).status()).isEqualTo(204);
	}

	@Test
	void unknownProductsAndGuestsAreRefused() {
		assertThat(api.get("/api/products/1000000000000001/reviews", null).message()).isEqualTo("Product not found.");
		Answer missing = api.post("/api/products/1000000000000001/reviews", Map.of("rating", 3), people.customer().accessToken());
		assertThat(missing.status()).isEqualTo(404);
		assertThat(api.post("/api/products/" + product() + "/reviews", Map.of("rating", 3), null).status()).isEqualTo(401);
	}

	@Test
	void twoFirstReviewsAtOnceGiveOne() throws Exception {
		String path = "/api/products/" + product() + "/reviews";
		String token = people.customer().accessToken();
		List<Callable<Integer>> both = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			both.add(() -> api.post(path, Map.of("rating", 5), token).status());
		}
		ExecutorService pool = Executors.newFixedThreadPool(2);
		List<Integer> statuses = new ArrayList<>();
		for (Future<Integer> answer : pool.invokeAll(both)) {
			statuses.add(answer.get());
		}
		pool.shutdown();
		assertThat(statuses).containsExactlyInAnyOrder(201, 409);
	}

	private long product() {
		return Shop.product(api, people.manager().accessToken(), 50, 3);
	}

}
