package com.ecommerce.store.repository.notification;

import java.sql.Timestamp;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import com.ecommerce.store.model.enums.MailStatus;

/** Each statement is its own short transaction: nothing here is held open while a mail goes out. */
@Repository
@RequiredArgsConstructor
public class SentMailRepository {

	private final JdbcClient jdbc;

	/**
	 * True when this caller may send the mail: the key is new, its last try failed, or a copy took it before
	 * {@code stale} and never finished.
	 */
	public boolean claim(String kind, String recipientHash, String subject, String dedupeKey, Instant now, Instant stale) {
		return jdbc.sql("""
				insert into sent_mail (kind, recipient_hash, subject, dedupe_key, status, created_at, updated_at)
				values (:kind, :recipient, :subject, :key, 'SENDING', :now, :now)
				on conflict (dedupe_key) do update set status = 'SENDING', error = null, updated_at = :now
				 where sent_mail.status = 'FAILED' or (sent_mail.status = 'SENDING' and sent_mail.updated_at < :stale)""")
			.param("kind", kind)
			.param("recipient", recipientHash)
			.param("subject", subject)
			.param("key", dedupeKey)
			.param("now", Timestamp.from(now))
			.param("stale", Timestamp.from(stale))
			.update() == 1;
	}

	public void finish(String dedupeKey, MailStatus status, String error, Instant now) {
		jdbc.sql("update sent_mail set status = :status, error = :error, updated_at = :now where dedupe_key = :key")
			.param("status", status.name())
			.param("error", error)
			.param("now", Timestamp.from(now))
			.param("key", dedupeKey)
			.update();
	}

}
