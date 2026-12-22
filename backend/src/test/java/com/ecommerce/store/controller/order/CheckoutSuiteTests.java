package com.ecommerce.store.controller.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.Containers;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;
import com.ecommerce.store.service.interfaces.catalog.InventoryService;

/** TESTING.md: concurrency and rollback for checkout, and the ledger check. */
@IntegrationTest
class CheckoutSuiteTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private InventoryService inventory;

	@Test
	void fiftyBuyersForOneUnitGiveOneOrder() throws Exception {
		long variant = Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 500, 1));
		List<String> buyers = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			String token = people.customer().accessToken();
			Shop.add(api, token, variant, 1);
			buyers.add(token);
		}
		List<Integer> statuses = all(buyers.stream().<Callable<Integer>>map(token -> () -> api
			.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), token).status()).toList());
		assertThat(statuses).containsOnlyOnce(201).doesNotContain(500);
		assertThat(statuses.stream().filter(status -> status == 409)).hasSize(49);
		assertThat(Shop.stock(api, variant)).isZero();
		assertThat(jdbc.sql("select count(*) from order_items where variant_id = ?").params(variant).query(Integer.class).single())
			.isEqualTo(1);
	}

	/** Every checkout locks variants in ascending id order, so baskets in opposite orders never wait in a circle. */
	@Test
	void basketsInOppositeOrdersDoNotDeadlock() throws Exception {
		String staff = people.manager().accessToken();
		long first = Shop.variantOf(api, Shop.product(api, staff, 10, 100));
		long second = Shop.variantOf(api, Shop.product(api, staff, 20, 100));
		List<Callable<Integer>> checkouts = new ArrayList<>();
		for (int i = 0; i < 20; i++) {
			String token = people.customer().accessToken();
			boolean forward = i % 2 == 0;
			Shop.add(api, token, forward ? first : second, 1);
			Shop.add(api, token, forward ? second : first, 1);
			checkouts.add(() -> api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), token).status());
		}
		assertThat(all(checkouts)).containsOnly(201).hasSize(20);
		assertThat(Shop.stock(api, first)).isEqualTo(80);
		assertThat(Shop.stock(api, second)).isEqualTo(80);
	}

	/**
	 * A failure right after each step of checkout: a trigger refuses the step's write. Nothing may be left: no
	 * order, no key, stock, coupon and cart as before.
	 */
	@ParameterizedTest
	@CsvSource({ "stock_movements, insert", "coupon_redemptions, insert", "orders, insert", "order_items, insert",
			"order_status_history, insert", "payment_attempts, insert", "idempotency_requests, update", "cart_items, delete" })
	void aFailureAfterAnyStepLeavesNothingBehind(String table, String operation) throws Exception {
		String staff = people.manager().accessToken();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 50, 6));
		String code = Shop.coupon(api, staff, "PERCENTAGE", 10);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 2);
		String key = "fail-" + UUID.randomUUID();
		int orders = count("orders");
		try (Connection owner = Containers.connect("matessa", "matessa_owner"); Statement sql = owner.createStatement()) {
			sql.execute("create or replace function shop.fail_here() returns trigger language plpgsql as $$ "
					+ "begin raise exception 'injected failure'; end $$");
			sql.execute("create trigger fail_here before " + operation + " on shop." + table
					+ " for each row execute function shop.fail_here()");
			try {
				Answer failed = api.send("POST", CheckoutTests.ORDERS, CheckoutTests.checkout("COD", code), token,
						Map.of("Idempotency-Key", key));
				assertThat(failed.status()).as(table).isEqualTo(500);
			}
			finally {
				sql.execute("drop trigger fail_here on shop." + table);
				sql.execute("drop function shop.fail_here()");
			}
		}
		assertThat(count("orders")).isEqualTo(orders);
		assertThat(jdbc.sql("select count(*) from idempotency_requests where idem_key = ?").params(key).query(Integer.class).single())
			.isZero();
		assertThat(Shop.stock(api, variant)).isEqualTo(6);
		assertThat(jdbc.sql("select used_count from coupons where code = ?").params(code).query(Integer.class).single()).isZero();
		assertThat(api.get("/api/cart", token).json().get("items")).hasSize(1);
		assertThat(api.send("POST", CheckoutTests.ORDERS, CheckoutTests.checkout("COD", code), token, Map.of("Idempotency-Key", key))
			.status()).as("the same key works afterwards").isEqualTo(201);
	}

	@Test
	void theLedgerCheckFindsALevelThatIsNotTheSumOfItsMovements() throws Exception {
		long variant = Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 5, 7));
		assertThat(inventory.checkLedger()).doesNotContain(variant);
		try (Connection owner = Containers.connect("matessa", "matessa_owner"); Statement sql = owner.createStatement()) {
			sql.execute("update shop.stock_levels set quantity = quantity + 1 where variant_id = " + variant);
			try {
				assertThat(inventory.checkLedger()).contains(variant);
			}
			finally {
				sql.execute("update shop.stock_levels set quantity = quantity - 1 where variant_id = " + variant);
			}
		}
		assertThat(inventory.checkLedger()).doesNotContain(variant);
	}

	private int count(String table) {
		return jdbc.sql("select count(*) from " + table).query(Integer.class).single();
	}

	private static List<Integer> all(List<Callable<Integer>> calls) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(calls.size());
		try {
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> answer : pool.invokeAll(calls)) {
				statuses.add(answer.get());
			}
			return statuses;
		}
		finally {
			pool.shutdown();
		}
	}

}
