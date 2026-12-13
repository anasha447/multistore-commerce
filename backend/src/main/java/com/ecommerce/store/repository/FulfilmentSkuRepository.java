package com.ecommerce.store.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Which variants the maker makes, under its SKU (ADR-0024). Read when an order is sent, never cached. */
@Repository
@RequiredArgsConstructor
public class FulfilmentSkuRepository {

	private final JdbcClient jdbc;

	/** The maker's SKU for one of our variants; {@code plain} is a catalogue item sent unprinted. */
	public record Link(String externalSku, boolean plain) {
	}

	/** The links of these variants, by variant id; a variant without one is not in the map. */
	public Map<Long, Link> findLinks(Collection<Long> variantIds) {
		if (variantIds.isEmpty()) {
			return Map.of();
		}
		return jdbc.sql("select variant_id, external_sku, plain from fulfilment_skus where variant_id in (:ids)")
			.param("ids", variantIds)
			.query((row, n) -> Map.entry(row.getLong("variant_id"), new Link(row.getString("external_sku"), row.getBoolean("plain"))))
			.list()
			.stream()
			.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	public boolean existsAny() {
		return jdbc.sql("select exists (select 1 from fulfilment_skus)").query(Boolean.class).single();
	}

	/** Links the variant or replaces its link. */
	public void link(long variantId, String provider, Link link, Instant now) {
		jdbc.sql("""
				insert into fulfilment_skus (variant_id, provider, external_sku, plain, created_at, updated_at)
				values (:variant, :provider, :sku, :plain, :now, :now)
				on conflict (variant_id) do update set provider = :provider, external_sku = :sku, plain = :plain, updated_at = :now""")
			.param("variant", variantId)
			.param("provider", provider)
			.param("sku", link.externalSku())
			.param("plain", link.plain())
			.param("now", Timestamp.from(now))
			.update();
	}

	/** True when there was a link. */
	public boolean unlink(long variantId) {
		return jdbc.sql("delete from fulfilment_skus where variant_id = :variant").param("variant", variantId).update() == 1;
	}

}
