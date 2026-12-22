package com.ecommerce.store.repository.fulfilment;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Which variants the maker makes, under its SKU (ADR-0024). Read when an order is sent, never cached. */
@Repository
@RequiredArgsConstructor
public class FulfilmentSkuRepository {

	private static final String VARIANTS = """
			select v.id, v.product_id, v.sku, v.size, v.color, l.external_sku, coalesce(l.plain, false) as plain
			from product_variants v left join fulfilment_skus l on l.variant_id = v.id""";

	/** Every product with how many of its active variants exist and are linked; {@code :pattern} is optional. */
	private static final String COUNTED = """
			select p.id, p.name, p.active, p.created_at,
			 count(v.id) filter (where v.active) as variants,
			 count(l.variant_id) filter (where v.active) as linked
			from products p
			left join product_variants v on v.product_id = p.id
			left join fulfilment_skus l on l.variant_id = v.id
			""";

	private static final String MATCHING = """
			where p.name ilike :pattern escape '!' or exists (select 1 from product_variants sv
			 left join fulfilment_skus sl on sl.variant_id = sv.id
			 where sv.product_id = p.id and (sv.sku ilike :pattern escape '!' or sl.external_sku ilike :pattern escape '!'))
			""";

	private static final RowMapper<VariantRow> VARIANT = (row, n) -> new VariantRow(row.getLong("id"), row.getLong("product_id"),
			row.getString("sku"), row.getString("size"), row.getString("color"), row.getString("external_sku"), row.getBoolean("plain"));

	private final JdbcClient jdbc;

	/** The maker's SKU for one of our variants; {@code plain} is a catalogue item sent unprinted. */
	public record Link(String externalSku, boolean plain) {
	}

	/** A product and how many of its active variants exist and are linked. */
	public record ProductRow(long productId, String name, String imageUrl, boolean active, int variants, int linked) {
	}

	/** One page of products, and how many there are in all. */
	public record ProductPage(List<ProductRow> content, long totalElements) {
	}

	/** A variant and its link; {@code externalSku} null when not linked. */
	public record VariantRow(long variantId, long productId, String sku, String size, String color, String externalSku,
			boolean plain) {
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

	/**
	 * @param complete null for every product; true for those whose active variants are all linked; false for the rest
	 * @param search matched, ignoring case, against the product name, our SKU and the maker's SKU; null for none
	 * @param orderBy one of the caller's fixed column lists, never text from a request
	 */
	public ProductPage findProducts(Boolean complete, String search, String orderBy, int limit, long offset) {
		String counted = COUNTED + ((search == null) ? "" : MATCHING) + " group by p.id";
		String kept = (complete == null) ? ""
				: complete ? " where c.variants > 0 and c.linked = c.variants" : " where c.linked < c.variants";
		String pattern = (search == null) ? null
				: "%" + search.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
		List<ProductRow> content = jdbc.sql("""
				select c.*, (select i.url from product_images i where i.product_id = c.id
				 order by i.is_primary desc, i.display_order, i.created_at limit 1) as image_url
				from (""" + counted + ") c" + kept + " order by " + orderBy + " limit :limit offset :offset")
			.param("pattern", pattern)
			.param("limit", limit)
			.param("offset", offset)
			.query((row, n) -> new ProductRow(row.getLong("id"), row.getString("name"), row.getString("image_url"),
					row.getBoolean("active"), row.getInt("variants"), row.getInt("linked")))
			.list();
		long total = jdbc.sql("select count(*) from (" + counted + ") c" + kept).param("pattern", pattern).query(Long.class).single();
		return new ProductPage(content, total);
	}

	/** The product's active variants, in creation order, with their links. */
	public List<VariantRow> findVariants(long productId) {
		return jdbc.sql(VARIANTS + " where v.product_id = :product and v.active order by v.created_at")
			.param("product", productId)
			.query(VARIANT)
			.list();
	}

	public Optional<VariantRow> findVariant(long variantId) {
		return jdbc.sql(VARIANTS + " where v.id = :variant").param("variant", variantId).query(VARIANT).optional();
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
