package com.ecommerce.store.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.model.BaseEntity;

/** What the orders tables refuse, whatever writes to them. */
@IntegrationTest
class OrderTableTests {

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private People people;

	@Test
	void anOrderBelongsToExactlyOneBuyerAndItsTotalAddsUp() {
		long user = people.customer().id();
		assertThat(insert(user, null, "100.00", "10.00", "90.00")).isEqualTo(1);
		assertThat(insert(null, "guest@example.com", "50.00", "0.00", "50.00")).isEqualTo(1);
		assertThatThrownBy(() -> insert(user, "guest@example.com", "50.00", "0.00", "50.00"))
			.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("orders_one_buyer");
		assertThatThrownBy(() -> insert(null, null, "50.00", "0.00", "50.00")).hasMessageContaining("orders_one_buyer");
		assertThatThrownBy(() -> insert(user, null, "100.00", "10.00", "95.00")).hasMessageContaining("orders_total");
	}

	@Test
	void theHistoryCannotBeChanged() {
		long order = BaseEntity.newId();
		jdbc.sql("""
				insert into orders (id, order_number, user_id, status, subtotal, discount_amount, total, shipping_address_snapshot,
				  payment_status, payment_method, shipping_status, created_at, updated_at)
				values (?, ?, ?, 'PENDING', 10, 0, 10, '{}'::jsonb, 'PENDING', 'COD', 'PENDING', now(), now())""")
			.params(order, "T-" + UUID.randomUUID().toString().substring(0, 12), people.customer().id())
			.update();
		jdbc.sql("insert into order_status_history (id, order_id, to_status, changed_at) values (?, ?, 'PENDING', now())")
			.params(BaseEntity.newId(), order)
			.update();
		assertThatThrownBy(() -> jdbc.sql("update order_status_history set to_status = 'PAID' where order_id = ?").params(order).update())
			.rootCause().hasMessageContaining("permission denied");
		assertThatThrownBy(() -> jdbc.sql("delete from order_status_history where order_id = ?").params(order).update())
			.rootCause().hasMessageContaining("permission denied");
	}

	private int insert(Long user, String guest, String subtotal, String discount, String total) {
		return jdbc.sql("""
				insert into orders (id, order_number, user_id, guest_email, status, subtotal, discount_amount, total,
				  shipping_address_snapshot, payment_status, payment_method, shipping_status, created_at, updated_at)
				values (?, ?, ?, ?, 'PENDING', ?::numeric, ?::numeric, ?::numeric, '{}'::jsonb, 'PENDING', 'COD', 'PENDING', now(), now())""")
			.params(BaseEntity.newId(), "T-" + UUID.randomUUID().toString().substring(0, 12), user, guest, subtotal, discount, total)
			.update();
	}

}
