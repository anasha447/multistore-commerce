package com.ecommerce.store.service.impl.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.service.interfaces.catalog.InventoryService;

@IntegrationTest
class InventoryTests {

	@Autowired
	private InventoryService inventory;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void aLevelIsSetWithAMovementOnlyWhenItChanges() {
		long variant = variant();
		set(variant, 10);
		set(variant, 10);
		set(variant, 4);
		assertThat(level(variant)).isEqualTo(4);
		assertThat(jdbc.sql("select delta from stock_movements where variant_id = ? order by id").param(variant).query(Integer.class).list())
			.containsExactly(10, -6);
		assertThat(movementSum(variant)).isEqualTo(level(variant));
	}

	@Test
	void aSaleTakesOnceAndAllOrNothing() {
		long first = variant();
		long second = variant();
		set(first, 5);
		set(second, 1);
		run(() -> inventory.take("order:A-1", Map.of(first, 2, second, 1)));
		run(() -> inventory.take("order:A-1", Map.of(first, 2, second, 1)));
		assertThat(level(first)).as("a repeated reference takes nothing").isEqualTo(3);
		assertThat(level(second)).isZero();

		assertThatExceptionOfType(ApiException.class).isThrownBy(() -> run(() -> inventory.take("order:A-2", Map.of(first, 1, second, 1))))
			.withMessage("Not enough stock.");
		assertThat(level(first)).as("nothing of a failed sale stays").isEqualTo(3);
		assertThat(movementSum(first)).isEqualTo(3);
		assertThat(movementSum(second)).isZero();
	}

	@Test
	void whatWasTakenIsPutBackOnce() {
		long variant = variant();
		set(variant, 5);
		run(() -> inventory.take("order:B-1", Map.of(variant, 3)));
		run(() -> inventory.putBack("order:B-1", Map.of(variant, 3)));
		run(() -> inventory.putBack("order:B-1", Map.of(variant, 3)));
		run(() -> inventory.putBack("order:never-sold", Map.of(variant, 3)));
		assertThat(level(variant)).isEqualTo(5);
		assertThat(movementSum(variant)).isEqualTo(5);
	}

	@Test
	void fiftyBuyersOfTenUnitsLeaveTenSalesAndZeroStock() throws Exception {
		long variant = variant();
		set(variant, 10);
		CountDownLatch go = new CountDownLatch(1);
		int sold = 0;
		try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
			List<Future<Boolean>> buyers = new ArrayList<>();
			for (int i = 0; i < 50; i++) {
				String reference = "order:C-" + i;
				buyers.add(pool.submit(() -> {
					go.await();
					try {
						run(() -> inventory.take(reference, Map.of(variant, 1)));
						return true;
					}
					catch (ApiException ex) {
						return false;
					}
				}));
			}
			go.countDown();
			for (Future<Boolean> buyer : buyers) {
				sold += buyer.get() ? 1 : 0;
			}
		}
		assertThat(sold).isEqualTo(10);
		assertThat(level(variant)).isZero();
		assertThat(movementSum(variant)).isZero();
	}

	@Test
	void theSameSaleSentTenTimesAtOnceTakesOnce() throws Exception {
		long variant = variant();
		set(variant, 10);
		CountDownLatch go = new CountDownLatch(1);
		try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
			List<Future<?>> retries = new ArrayList<>();
			for (int i = 0; i < 10; i++) {
				retries.add(pool.submit(() -> {
					go.await();
					run(() -> inventory.take("order:D-1", Map.of(variant, 2)));
					return null;
				}));
			}
			go.countDown();
			for (Future<?> retry : retries) {
				retry.get();
			}
		}
		assertThat(level(variant)).isEqualTo(8);
	}

	@Test
	void changesNeedTheCallersTransaction() {
		assertThatExceptionOfType(IllegalTransactionStateException.class).isThrownBy(() -> inventory.setLevel(variant(), 1));
	}

	@Test
	void theLedgerCannotBeRewritten() {
		long variant = variant();
		set(variant, 3);
		assertThatExceptionOfType(Exception.class)
			.isThrownBy(() -> jdbc.sql("update stock_movements set delta = 99 where variant_id = ?").param(variant).update());
		assertThatExceptionOfType(Exception.class)
			.isThrownBy(() -> jdbc.sql("delete from stock_movements where variant_id = ?").param(variant).update());
	}

	private void set(long variant, int quantity) {
		run(() -> inventory.setLevel(variant, quantity));
	}

	private void run(Runnable change) {
		transaction.executeWithoutResult(status -> change.run());
	}

	private int level(long variant) {
		return jdbc.sql("select quantity from stock_levels where variant_id = ?").param(variant).query(Integer.class).single();
	}

	private int movementSum(long variant) {
		return jdbc.sql("select coalesce(sum(delta), 0) from stock_movements where variant_id = ?").param(variant).query(Integer.class).single();
	}

	/** A product with one variant, written straight to the tables. */
	private long variant() {
		String suffix = UUID.randomUUID().toString().substring(0, 12);
		long category = BaseEntity.newId();
		long product = BaseEntity.newId();
		long variant = BaseEntity.newId();
		jdbc.sql("insert into categories (id, name, slug, active, created_at, updated_at) values (?, 'C', ?, true, now(), now())")
			.params(category, "c-" + suffix).update();
		jdbc.sql("""
				insert into products (id, category_id, name, slug, base_price, active, created_at, updated_at)
				values (?, ?, 'P', ?, 10, true, now(), now())""").params(product, category, "p-" + suffix).update();
		jdbc.sql("""
				insert into product_variants (id, product_id, sku, active, is_default, created_at, updated_at)
				values (?, ?, ?, true, true, now(), now())""").params(variant, product, "SKU-" + suffix).update();
		return variant;
	}

}
