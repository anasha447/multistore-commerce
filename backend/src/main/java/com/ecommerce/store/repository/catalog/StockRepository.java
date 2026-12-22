package com.ecommerce.store.repository.catalog;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import com.ecommerce.store.model.enums.StockReason;

/**
 * Stock levels and the ledger of movements. Plain SQL: every change is one guarded statement, never a read
 * followed by a write. The app's database role can add movements but never change or delete them.
 */
@Repository
@RequiredArgsConstructor
public class StockRepository {

	private final JdbcClient jdbc;

	public Map<Long, Integer> findLevels(Collection<Long> variantIds) {
		Map<Long, Integer> levels = new HashMap<>();
		if (variantIds.isEmpty()) {
			return levels;
		}
		jdbc.sql("select variant_id, quantity from stock_levels where variant_id in (:ids)")
			.param("ids", variantIds)
			.query((rs, row) -> levels.put(rs.getLong(1), rs.getInt(2)))
			.list();
		return levels;
	}

	/** Variants whose level is not the sum of their movements. Empty when the ledger is right. */
	public List<Long> findLedgerMismatches() {
		return jdbc.sql("""
				select l.variant_id from stock_levels l
				  left join (select variant_id, sum(delta) as total from stock_movements group by variant_id) m
				    on m.variant_id = l.variant_id
				 where l.quantity <> coalesce(m.total, 0)
				 order by l.variant_id""").query(Long.class).list();
	}

	/** Locks the rows in ascending id order, the order every transaction uses, so two cannot wait for each other. */
	public void lock(Collection<Long> variantIds) {
		if (!variantIds.isEmpty()) {
			jdbc.sql("select variant_id from stock_levels where variant_id in (:ids) order by variant_id for update")
				.param("ids", variantIds)
				.query(Long.class)
				.list();
		}
	}

	public boolean existsMovement(String reference, Long variantId, StockReason reason) {
		return jdbc.sql("select exists (select 1 from stock_movements where reference = ? and variant_id = ? and reason = ?)")
			.params(reference, variantId, reason.name())
			.query(Boolean.class)
			.single();
	}

	/** The variant's restock level; empty when it has none. */
	public Optional<Integer> findRestockLevel(Long variantId) {
		return jdbc.sql("select restock_level from product_variants where id = ? and restock_level is not null")
			.params(variantId)
			.query(Integer.class)
			.optional();
	}

	/** Adds the change if the level stays at zero or above; empty when it would not. */
	public Optional<Integer> change(Long variantId, int delta) {
		List<Integer> after = jdbc.sql("""
				update stock_levels set quantity = quantity + :delta, version = version + 1, updated_at = now()
				 where variant_id = :id and quantity + :delta >= 0
				returning quantity""")
			.param("delta", delta)
			.param("id", variantId)
			.query(Integer.class)
			.list();
		return after.stream().findFirst();
	}

	/** Sets the level and answers the level before; empty when the variant had no level yet. */
	public Optional<Integer> set(Long variantId, int quantity) {
		List<Integer> before = jdbc.sql("""
				with old as (select quantity from stock_levels where variant_id = :id for update)
				update stock_levels s set quantity = :quantity, version = s.version + 1, updated_at = now()
				  from old where s.variant_id = :id
				returning old.quantity""")
			.param("id", variantId)
			.param("quantity", quantity)
			.query(Integer.class)
			.list();
		return before.stream().findFirst();
	}

	public void addLevel(Long variantId, int quantity) {
		jdbc.sql("insert into stock_levels (variant_id, quantity) values (?, ?)").params(variantId, quantity).update();
	}

	public void addMovement(Long variantId, int delta, int quantityAfter, StockReason reason, String reference, Long actorId) {
		jdbc.sql("""
				insert into stock_movements (variant_id, delta, quantity_after, reason, reference, actor_id)
				values (?, ?, ?, ?, ?, ?)""")
			.params(variantId, delta, quantityAfter, reason.name(), reference, actorId)
			.update();
	}

}
