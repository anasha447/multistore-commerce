package com.ecommerce.store.controller.order;

import static com.ecommerce.store.contract.Shape.assertShape;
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
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.SqlCounter;
import com.ecommerce.store.controller.catalog.ProductTests;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;

@IntegrationTest
class OrderReadTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private SqlCounter sql;

	@Test
	void customersSeeTheirOwnOrdersNewestFirst() {
		long variant = variant(20);
		Person shopper = people.customer();
		List<Long> placed = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			placed.add(order(shopper.accessToken(), variant));
		}
		JsonNode page = api.get("/api/orders?size=100", shopper.accessToken()).json();
		assertShape(page, "Page<OrderSummaryResponse>");
		assertThat(ProductTests.ids(page.get("content"))).containsExactly(placed.get(2), placed.get(1), placed.get(0));
		assertThat(page.get("page").get("totalElements").asInt()).isEqualTo(3);
		assertThat(api.get("/api/orders?sort=createdAt,asc", shopper.accessToken()).json().get("content").get(0).get("id").asLong())
			.isEqualTo(placed.get(0));
		assertThat(api.get("/api/orders?sort=id", shopper.accessToken()).status()).isEqualTo(400);

		long id = placed.get(0);
		JsonNode order = api.get("/api/orders/" + id, shopper.accessToken()).json();
		assertShape(order, "OrderResponse");
		assertThat(order.get("customerName").asString()).isEqualTo("Asha Rao");
		assertThat(order.get("customerEmail").asString()).isEqualToIgnoringCase(shopper.email());
		JsonNode asStaff = api.get("/api/orders/" + id, people.manager().accessToken()).json();
		assertThat(asStaff.get("customerEmail").asString()).as("staff see the customer, not themselves").isEqualToIgnoringCase(shopper.email());
		assertShape(api.get("/api/orders/by-number/" + order.get("orderNumber").asString(), shopper.accessToken()).json(),
				"OrderResponse");
		JsonNode history = api.get("/api/orders/" + id + "/history", shopper.accessToken()).json();
		assertShape(history, "List<OrderStatusHistoryResponse>");
		assertThat(history.get(0).get("fromStatus").isNull()).isTrue();
		assertThat(history.get(0).get("toStatus").asString()).isEqualTo("PENDING");
		assertThat(history.get(0).get("changedBy").asLong()).isEqualTo(shopper.id());
	}

	@Test
	void someoneElsesOrderIsNotFoundButStaffSeeEveryOrder() {
		long variant = variant(20);
		String owner = people.customer().accessToken();
		long id = order(owner, variant);
		String number = api.get("/api/orders/" + id, owner).json().get("orderNumber").asString();
		String stranger = people.customer().accessToken();
		for (String path : List.of("/api/orders/" + id, "/api/orders/by-number/" + number, "/api/orders/" + id + "/history",
				"/api/orders/1000000000000001")) {
			assertThat(api.get(path, stranger).status()).as(path).isEqualTo(404);
		}
		assertThat(api.get("/api/orders?size=100", stranger).json().get("content")).isEmpty();
		assertThat(api.get("/api/orders/admin", stranger).status()).isEqualTo(403);

		String guestEmail = "seen-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		Map<String, Object> guest = new java.util.HashMap<>(CheckoutTests.checkout("COD", null));
		guest.put("guestEmail", guestEmail);
		guest.put("items", List.of(Map.of("productVariantId", variant, "quantity", 1)));
		long guestOrder = api.post("/api/orders/guest", guest, null).json().get("id").asLong();

		String staff = people.manager().accessToken();
		assertThat(api.get("/api/orders/" + id, staff).status()).isEqualTo(200);
		assertThat(api.get("/api/orders/" + guestOrder, staff).json().get("userId").isNull()).isTrue();
		JsonNode all = api.get("/api/orders/admin?size=1000&sort=createdAt,desc", staff).json();
		assertShape(all, "Page<OrderSummaryResponse>");
		assertThat(ProductTests.ids(all.get("content"))).contains(id, guestOrder);
	}

	@Test
	void aPageOfOrdersCostsTheSameStatementsWhateverItHolds() {
		long variant = variant(20);
		Person few = people.customer();
		Person many = people.customer();
		order(few.accessToken(), variant);
		for (int i = 0; i < 6; i++) {
			order(many.accessToken(), variant);
		}
		int one = sql.during(() -> api.get("/api/orders?size=100", few.accessToken()));
		int six = sql.during(() -> api.get("/api/orders?size=100", many.accessToken()));
		assertThat(six).isEqualTo(one);
	}

	private long order(String token, long variant) {
		Shop.add(api, token, variant, 1);
		return api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), token).json().get("id").asLong();
	}

	private long variant(int stock) {
		return Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 30, stock));
	}

}
