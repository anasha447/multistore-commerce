package com.ecommerce.store.controller.order;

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
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;

@IntegrationTest
class OrderMoveTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void aCustomerCancelsTheirOrderAndGetsStockAndCouponBackOnce() {
		String staff = people.manager().accessToken();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 100, 5));
		String code = Shop.coupon(api, staff, "FIXED_AMOUNT", 10);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 2);
		JsonNode order = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", code), token).json();
		long id = order.get("id").asLong();
		assertThat(Shop.stock(api, variant)).isEqualTo(3);

		assertThat(api.post(path(id, "cancel"), null, people.customer().accessToken()).status()).as("not theirs").isEqualTo(404);
		JsonNode cancelled = api.post(path(id, "cancel"), null, token).json();
		assertThat(cancelled.get("status").asString()).isEqualTo("CANCELLED");
		assertThat(cancelled.get("paymentStatus").asString()).as("nothing was paid").isEqualTo("PENDING");
		assertThat(Shop.stock(api, variant)).isEqualTo(5);
		assertThat(usedCount(code)).isZero();

		Answer twice = api.post(path(id, "cancel"), null, token);
		assertThat(twice.status()).isEqualTo(409);
		assertThat(twice.message()).isEqualTo("Order is already cancelled");
		assertThat(Shop.stock(api, variant)).as("returned once").isEqualTo(5);
		assertThat(jdbc.sql("select sum(delta) from stock_movements where variant_id = ?").params(variant).query(Integer.class).single())
			.as("the ledger adds up").isEqualTo(5);
		JsonNode history = api.get(path(id, "history"), token).json();
		assertThat(history.findValuesAsString("toStatus")).containsExactly("PENDING", "CANCELLED");
	}

	@Test
	void cancellingAPaidOrderRefundsIt() {
		String token = people.customer().accessToken();
		Shop.add(api, token, Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 60, 2)), 1);
		long id = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("ONLINE", null), token).json().get("id").asLong();
		JsonNode cancelled = api.post(path(id, "cancel"), null, people.manager().accessToken()).json();
		assertThat(cancelled.get("paymentStatus").asString()).isEqualTo("REFUNDED");
		assertThat(jdbc.sql("select status from payment_attempts where order_id = ?").params(id).query(String.class).single())
			.isEqualTo("REFUNDED");
		assertThat(audit("ORDER_CANCELLED", id)).as("staff moves are audited").isEqualTo(1);
	}

	@Test
	void staffMoveAnOrderOnlyAlongTheLegalPath() {
		String staff = people.manager().accessToken();
		String token = people.customer().accessToken();
		Shop.add(api, token, Shop.variantOf(api, Shop.product(api, staff, 75, 4)), 1);
		long id = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), token).json().get("id").asLong();

		Answer illegal = status(id, "SHIPPED", staff);
		assertThat(illegal.status()).isEqualTo(400);
		assertThat(illegal.message()).isEqualTo("Illegal status transition");
		assertThat(status(id, "PAID", token).status()).as("staff only").isEqualTo(403);

		JsonNode paid = status(id, "PAID", staff).json();
		assertThat(paid.get("paymentStatus").asString()).as("the cash arrived").isEqualTo("COMPLETED");
		assertThat(jdbc.sql("select status from payment_attempts where order_id = ?").params(id).query(String.class).single())
			.isEqualTo("COMPLETED");
		JsonNode sent = api.put(path(id, "shipping"), Map.of("shippingMethod", "Express", "trackingNumber", "DL123456"), staff).json();
		assertThat(sent.get("trackingNumber").asString()).isEqualTo("DL123456");
		assertThat(status(id, "SHIPPED", staff).json().get("shippingStatus").asString()).isEqualTo("SHIPPED");

		Answer late = api.post(path(id, "cancel"), null, token);
		assertThat(late.status()).isEqualTo(409);
		assertThat(late.message()).isEqualTo("Order cannot be cancelled after it has shipped");
		assertThat(status(id, "DELIVERED", staff).json().get("shippingStatus").asString()).isEqualTo("DELIVERED");
		assertThat(status(id, "PAID", staff).status()).isEqualTo(400);

		JsonNode history = api.get(path(id, "history"), token).json();
		assertThat(history.findValuesAsString("toStatus")).containsExactly("PENDING", "PAID", "SHIPPED", "DELIVERED");
		assertThat(history.get(2).get("note").asString()).isEqualTo("moved by test");
		assertThat(audit("ORDER_STATUS_CHANGED", id)).isEqualTo(3);
		assertThat(audit("ORDER_SHIPPING_CHANGED", id)).isEqualTo(1);
	}

	@Test
	void twoStaffMovingTheSameOrderAtOnceDoNotBothWin() throws Exception {
		String staff = people.manager().accessToken();
		String token = people.customer().accessToken();
		Shop.add(api, token, Shop.variantOf(api, Shop.product(api, staff, 75, 4)), 1);
		long id = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), token).json().get("id").asLong();
		List<Callable<Integer>> both = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			both.add(() -> status(id, "PAID", staff).status());
		}
		ExecutorService pool = Executors.newFixedThreadPool(2);
		List<Integer> statuses = new ArrayList<>();
		for (Future<Integer> answer : pool.invokeAll(both)) {
			statuses.add(answer.get());
		}
		pool.shutdown();
		assertThat(statuses).containsOnlyOnce(200).containsAnyOf(400, 409);
		assertThat(api.get(path(id, "history"), token).json()).hasSize(2);
	}

	private Answer status(long id, String status, String token) {
		return api.put(path(id, "status"), Map.of("status", status, "note", "moved by test"), token);
	}

	private int usedCount(String code) {
		return jdbc.sql("select used_count from coupons where code = ?").params(code).query(Integer.class).single();
	}

	private int audit(String action, long id) {
		return jdbc.sql("select count(*) from audit_entries where action = ? and entity_id = ?").params(action, String.valueOf(id)).query(Integer.class)
			.single();
	}

	private static String path(long id, String what) {
		return "/api/orders/" + id + "/" + what;
	}

}
