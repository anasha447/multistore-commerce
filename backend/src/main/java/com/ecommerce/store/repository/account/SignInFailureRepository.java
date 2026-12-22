package com.ecommerce.store.repository.account;

import java.sql.Timestamp;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Wrong passwords by account and network. Plain SQL: counting is one statement, so guesses sent together all count. */
@Repository
@RequiredArgsConstructor
public class SignInFailureRepository {

	private final JdbcClient jdbc;

	/**
	 * The last allowed failure locks and starts counting again; while locked nothing changes. An unknown email counts
	 * nothing. The email must be normalised, and more than one failure allowed.
	 */
	public void count(String email, String network, int allowed, Instant lockUntil, Instant now) {
		jdbc.sql("""
				insert into sign_in_failures as f (user_id, network, failures, updated_at)
				select id, :network, 1, :now from users where lower(email) = :email
				on conflict (user_id, network) do update
				   set failures = case when f.failures + 1 >= :allowed then 0 else f.failures + 1 end,
					   locked_until = case when f.failures + 1 >= :allowed then cast(:lockUntil as timestamptz) end,
					   updated_at = excluded.updated_at
				 where f.locked_until is null or f.locked_until <= excluded.updated_at""")
			.param("email", email)
			.param("network", network)
			.param("allowed", allowed)
			.param("lockUntil", Timestamp.from(lockUntil))
			.param("now", Timestamp.from(now))
			.update();
	}

	public boolean existsLock(Long userId, String network, Instant now) {
		return jdbc.sql("select exists (select 1 from sign_in_failures where user_id = ? and network = ? and locked_until > ?)")
			.params(userId, network, Timestamp.from(now))
			.query(Boolean.class)
			.single();
	}

	public void delete(Long userId, String network) {
		jdbc.sql("delete from sign_in_failures where user_id = ? and network = ?").params(userId, network).update();
	}

	public int deleteOlderThan(Instant moment) {
		return jdbc.sql("delete from sign_in_failures where updated_at < ?").params(Timestamp.from(moment)).update();
	}

}
