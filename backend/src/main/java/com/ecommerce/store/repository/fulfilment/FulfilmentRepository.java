package com.ecommerce.store.repository.fulfilment;

import com.ecommerce.store.model.enums.FulfilmentStatus;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Each statement is its own short transaction: nothing here is held open while Qikink is called. */
@Repository
@RequiredArgsConstructor
public class FulfilmentRepository {

	private final JdbcClient jdbc;

	/** An order at the maker, still on its way. */
	public record Sent(long orderId, long externalId) {
	}

	/**
	 * True when this caller may send the order: it is new, its last try failed on the way, or a copy took it before
	 * {@code stale} and never finished.
	 */
	public boolean claim(long orderId, String provider, String reference, Instant now, Instant stale) {
		return jdbc.sql("""
				insert into fulfilments (order_id, provider, reference, status, created_at, updated_at)
				values (:order, :provider, :reference, 'SENDING', :now, :now)
				on conflict (order_id) do update set status = 'SENDING', error = null, attempts = fulfilments.attempts + 1,
				 updated_at = :now
				 where fulfilments.status = 'FAILED' or (fulfilments.status = 'SENDING' and fulfilments.updated_at < :stale)""")
			.param("order", orderId)
			.param("provider", provider)
			.param("reference", reference)
			.param("now", Timestamp.from(now))
			.param("stale", Timestamp.from(stale))
			.update() == 1;
	}

	public void sent(long orderId, long externalId, Instant now) {
		jdbc.sql("update fulfilments set status = 'SENT', external_id = :external, error = null, updated_at = :now where order_id = :order")
			.param("external", externalId)
			.param("now", Timestamp.from(now))
			.param("order", orderId)
			.update();
	}

	/** FAILED (tried again) or HELD (staff), with why. */
	public void stop(long orderId, FulfilmentStatus status, String error, Instant now) {
		jdbc.sql("update fulfilments set status = :status, error = :error, updated_at = :now where order_id = :order")
			.param("status", status.name())
			.param("error", (error == null || error.length() <= 300) ? error : error.substring(0, 300))
			.param("now", Timestamp.from(now))
			.param("order", orderId)
			.update();
	}

	/** The maker's latest word; DONE once delivered. */
	public void seen(long orderId, String externalStatus, boolean done, Instant now) {
		jdbc.sql("""
				update fulfilments set external_status = :external, updated_at = :now,
				 status = case when :done then 'DONE' else status end
				 where order_id = :order""")
			.param("external", (externalStatus.length() <= 60) ? externalStatus : externalStatus.substring(0, 60))
			.param("done", done)
			.param("now", Timestamp.from(now))
			.param("order", orderId)
			.update();
	}

	/** Sent orders, the longest unchecked first. */
	public List<Sent> open(int limit) {
		return jdbc.sql("select order_id, external_id from fulfilments where status = 'SENT' order by updated_at limit :limit")
			.param("limit", limit)
			.query((row, n) -> new Sent(row.getLong("order_id"), row.getLong("external_id")))
			.list();
	}

	public Optional<FulfilmentStatus> status(long orderId) {
		return jdbc.sql("select status from fulfilments where order_id = :order")
			.param("order", orderId)
			.query((row, n) -> FulfilmentStatus.valueOf(row.getString("status")))
			.optional();
	}

}
