package com.ecommerce.store.repository.analytics;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Read-only SQL across modules for the dashboards (ADR-0007), and the refresh of the analytics views. "Paid"
 * means payment COMPLETED. Rows are plain records here; the service turns them into answers.
 */
@Repository
@RequiredArgsConstructor
public class AnalyticsRepository {

	private static final String VIEWS_LOCK = "select pg_try_advisory_xact_lock(7311055)";

	private final JdbcClient jdbc;

	/** Paid revenue since each moment, plus counts over paid orders. */
	public record PaidFigures(BigDecimal today, BigDecimal week, BigDecimal month, BigDecimal lastMonth, BigDecimal year,
			BigDecimal allTime, long orders, BigDecimal discounts, long withCoupon) {
	}

	public record Refunds(long count, BigDecimal amount) {
	}

	public record MethodRow(String method, long orders, BigDecimal revenue) {
	}

	public record TrendRow(String month, BigDecimal revenue) {
	}

	public record ProductRow(long variantId, String sku, String name, long unitsSold, BigDecimal revenue) {
	}

	public record CustomerRow(long userId, long orders, BigDecimal totalSpent) {
	}

	public record StateRow(String state, long orders) {
	}

	public record ActiveCounts(long products, long variants, long categories) {
	}

	public record Inventory(BigDecimal value, long low, long out) {
	}

	public record Promotions(long coupons, long discounts) {
	}

	public record LowStockRow(long variantId, String sku, int quantity, int restockLevel) {
	}

	public record RatedRow(long productId, String name, double rating, long reviews) {
	}

	public record WishedRow(long variantId, String sku, long count) {
	}

	public record Accounts(long all, long sinceMonth, long sinceYear) {
	}

	public PaidFigures paidFigures(Instant day, Instant week, Instant month, Instant lastMonth, Instant year) {
		return jdbc.sql("""
				select coalesce(sum(total) filter (where created_at >= :day), 0),
				       coalesce(sum(total) filter (where created_at >= :week), 0),
				       coalesce(sum(total) filter (where created_at >= :month), 0),
				       coalesce(sum(total) filter (where created_at >= :lastMonth and created_at < :month), 0),
				       coalesce(sum(total) filter (where created_at >= :year), 0),
				       coalesce(sum(total), 0),
				       count(*),
				       coalesce(sum(discount_amount), 0),
				       count(*) filter (where coupon_code is not null)
				  from orders where payment_status = 'COMPLETED'""")
			.param("day", Timestamp.from(day))
			.param("week", Timestamp.from(week))
			.param("month", Timestamp.from(month))
			.param("lastMonth", Timestamp.from(lastMonth))
			.param("year", Timestamp.from(year))
			.query((rs, row) -> new PaidFigures(rs.getBigDecimal(1), rs.getBigDecimal(2), rs.getBigDecimal(3), rs.getBigDecimal(4),
					rs.getBigDecimal(5), rs.getBigDecimal(6), rs.getLong(7), rs.getBigDecimal(8), rs.getLong(9)))
			.single();
	}

	/** Every status that has orders. */
	public Map<String, Long> ordersByStatus() {
		Map<String, Long> counts = new LinkedHashMap<>();
		jdbc.sql("select status, count(*) from orders group by status order by status")
			.query((rs, row) -> counts.put(rs.getString(1), rs.getLong(2)))
			.list();
		return counts;
	}

	/** Orders with payment REFUNDED. */
	public Refunds refunds() {
		return jdbc.sql("select count(*), coalesce(sum(total), 0) from orders where payment_status = 'REFUNDED'")
			.query((rs, row) -> new Refunds(rs.getLong(1), rs.getBigDecimal(2)))
			.single();
	}

	public List<MethodRow> paidByMethod() {
		return jdbc.sql("""
				select payment_method, count(*), sum(total) from orders where payment_status = 'COMPLETED'
				 group by payment_method order by 3 desc, 1""")
			.query((rs, row) -> new MethodRow(rs.getString(1), rs.getLong(2), rs.getBigDecimal(3)))
			.list();
	}

	/** Hours from creation to the SHIPPED history row, on average; empty when none shipped. */
	public Optional<BigDecimal> averageHoursToShip() {
		List<BigDecimal> average = jdbc.sql("""
				select avg(extract(epoch from (h.changed_at - o.created_at)) / 3600)
				  from orders o join order_status_history h on h.order_id = o.id and h.to_status = 'SHIPPED'""")
			.query((rs, row) -> rs.getBigDecimal(1))
			.list();
		return Optional.ofNullable(average.getFirst());
	}

	public List<TrendRow> revenueTrend(String fromMonth) {
		return jdbc.sql("select month, revenue from mv_revenue_trend where month >= ? order by month")
			.params(fromMonth)
			.query((rs, row) -> new TrendRow(rs.getString(1), rs.getBigDecimal(2)))
			.list();
	}

	public List<ProductRow> topProducts(int limit) {
		return jdbc.sql("select variant_id, sku, product_name, units_sold, revenue from mv_top_products order by revenue desc, sku limit ?")
			.params(limit)
			.query((rs, row) -> new ProductRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4), rs.getBigDecimal(5)))
			.list();
	}

	public List<CustomerRow> topCustomers(int limit) {
		return jdbc.sql("select user_id, orders, total_spent from mv_top_customers order by total_spent desc, user_id limit ?")
			.params(limit)
			.query((rs, row) -> new CustomerRow(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3)))
			.list();
	}

	/** Every order except cancelled, by shipping state; no state counts as "Other". Largest first. */
	public List<StateRow> ordersByState() {
		return jdbc.sql("""
				select coalesce(nullif(trim(shipping_state), ''), 'Other') as state, count(*) from orders
				 where status <> 'CANCELLED' group by 1 order by 2 desc, 1""")
			.query((rs, row) -> new StateRow(rs.getString(1), rs.getLong(2)))
			.list();
	}

	public ActiveCounts activeCounts() {
		return jdbc.sql("""
				select (select count(*) from products where active), (select count(*) from product_variants where active),
				       (select count(*) from categories where active)""")
			.query((rs, row) -> new ActiveCounts(rs.getLong(1), rs.getLong(2), rs.getLong(3)))
			.single();
	}

	/** Stock value, low and out, over active variants of active products. */
	public Inventory inventory() {
		return jdbc.sql("""
				select coalesce(sum(s.quantity * coalesce(v.price_override, p.base_price)), 0),
				       count(*) filter (where v.restock_level is not null and s.quantity <= v.restock_level),
				       count(*) filter (where s.quantity = 0)
				  from product_variants v
				  join products p on p.id = v.product_id
				  join stock_levels s on s.variant_id = v.id
				 where v.active and p.active""")
			.query((rs, row) -> new Inventory(rs.getBigDecimal(1), rs.getLong(2), rs.getLong(3)))
			.single();
	}

	public long reviews() {
		return jdbc.sql("select count(*) from reviews").query(Long.class).single();
	}

	/** Coupons marked active, and discounts active and inside their dates. */
	public Promotions activePromotions(Instant now) {
		return jdbc.sql("""
				select (select count(*) from coupons where active),
				       (select count(*) from discounts where active and valid_from <= :now and valid_to > :now)""")
			.param("now", Timestamp.from(now))
			.query((rs, row) -> new Promotions(rs.getLong(1), rs.getLong(2)))
			.single();
	}

	public List<LowStockRow> lowStock(int limit) {
		return jdbc.sql("""
				select v.id, v.sku, s.quantity, v.restock_level
				  from product_variants v
				  join products p on p.id = v.product_id
				  join stock_levels s on s.variant_id = v.id
				 where v.active and p.active and v.restock_level is not null and s.quantity <= v.restock_level
				 order by s.quantity, v.sku limit ?""")
			.params(limit)
			.query((rs, row) -> new LowStockRow(rs.getLong(1), rs.getString(2), rs.getInt(3), rs.getInt(4)))
			.list();
	}

	public List<RatedRow> topRated(int limit) {
		return jdbc.sql("""
				select p.id, p.name, round(avg(r.rating), 2), count(*)
				  from reviews r join products p on p.id = r.product_id
				 group by p.id, p.name order by 3 desc, 4 desc, p.name limit ?""")
			.params(limit)
			.query((rs, row) -> new RatedRow(rs.getLong(1), rs.getString(2), rs.getDouble(3), rs.getLong(4)))
			.list();
	}

	public List<WishedRow> mostWishlisted(int limit) {
		return jdbc.sql("""
				select v.id, v.sku, count(*) from wishlist_items w join product_variants v on v.id = w.variant_id
				 group by v.id, v.sku order by 3 desc, v.sku limit ?""")
			.params(limit)
			.query((rs, row) -> new WishedRow(rs.getLong(1), rs.getString(2), rs.getLong(3)))
			.list();
	}

	public Accounts accounts(Instant month, Instant year) {
		return jdbc.sql("""
				select count(*), count(*) filter (where created_at >= :month), count(*) filter (where created_at >= :year)
				  from users""")
			.param("month", Timestamp.from(month))
			.param("year", Timestamp.from(year))
			.query((rs, row) -> new Accounts(rs.getLong(1), rs.getLong(2), rs.getLong(3)))
			.single();
	}

	/** An account counts once per role. */
	public Map<String, Long> accountsByRole() {
		Map<String, Long> counts = new LinkedHashMap<>();
		jdbc.sql("select role, count(*) from user_roles group by role order by role")
			.query((rs, row) -> counts.put(rs.getString(1), rs.getLong(2)))
			.list();
		return counts;
	}

	/** In a transaction: false when another copy is refreshing right now. */
	public boolean lockViews() {
		return Boolean.TRUE.equals(jdbc.sql(VIEWS_LOCK).query(Boolean.class).single());
	}

	public void refreshViews() {
		for (String view : List.of("mv_top_products", "mv_top_customers", "mv_revenue_trend")) {
			jdbc.sql("refresh materialized view concurrently " + view).update();
		}
	}

}
