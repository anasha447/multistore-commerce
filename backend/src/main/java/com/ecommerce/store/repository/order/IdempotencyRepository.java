package com.ecommerce.store.repository.order;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Checkout keys. Plain SQL: the claim is one statement that waits on another request's uncommitted claim. */
@Repository
@RequiredArgsConstructor
public class IdempotencyRepository {

	private final JdbcClient jdbc;

	public record Claim(String requester, String requestHash, Long orderId) {
	}

	public Optional<Claim> find(String key) {
		return jdbc.sql("select requester, request_hash, order_id from idempotency_requests where idem_key = ?")
			.params(key)
			.query((rs, row) -> new Claim(rs.getString(1), rs.getString(2), (Long) rs.getObject(3)))
			.optional();
	}

	/** False when the key is taken. Waits while another transaction holds it, up to the lock timeout. */
	public boolean claim(String key, String requester, String requestHash, Instant now) {
		return jdbc.sql("""
				insert into idempotency_requests (idem_key, requester, request_hash, created_at) values (?, ?, ?, ?)
				on conflict (idem_key) do nothing""")
			.params(key, requester, requestHash, Timestamp.from(now))
			.update() == 1;
	}

	public void attach(String key, Long orderId) {
		jdbc.sql("update idempotency_requests set order_id = ? where idem_key = ?").params(orderId, key).update();
	}

	public int deleteOlderThan(Instant moment) {
		return jdbc.sql("delete from idempotency_requests where created_at < ?").params(Timestamp.from(moment)).update();
	}

}
