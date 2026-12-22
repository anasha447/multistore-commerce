package com.ecommerce.store.controller.analytics;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;
import com.ecommerce.store.controller.order.CheckoutTests;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.service.interfaces.analytics.AnalyticsService;
import com.ecommerce.store.service.support.OrderNumbers;

/** Every dashboard figure, as the change known orders make to it (the database is shared with other tests). */
@IntegrationTest
class AnalyticsTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private AnalyticsService analytics;

	@Autowired
	private CacheManager caches;

	@Test
	void salesFiguresCountPaidOrdersOnly() {
		String staff = people.manager().accessToken();
		JsonNode before = sales(staff);
		long variant = Shop.variantOf(api, Shop.product(api, staff, 1000, 10));
		String code = Shop.coupon(api, staff, "FIXED_AMOUNT", 100);
		long paidOnline = order("ONLINE", code, variant, 2, "Kerala");
		long paidCod = order("COD", null, variant, 1, "Kerala");
		api.put("/api/orders/" + paidCod + "/status", Map.of("status", "PAID"), staff);
		api.put("/api/orders/" + paidCod + "/status", Map.of("status", "SHIPPED"), staff);
		order("COD", null, variant, 1, "Kerala");
		long refunded = order("ONLINE", null, variant, 1, "Kerala");
		api.post("/api/orders/" + refunded + "/cancel", null, staff);

		JsonNode after = sales(staff);
		assertShape(after, "SalesAnalyticsResponse");
		// paid: 2000 - 100 = 1900 online, 1000 cash; the pending cash order and the refunded one do not count
		for (String period : List.of("today", "thisWeek", "thisMonth", "thisYear", "allTime")) {
			assertThat(delta(before, after, "revenue", period)).as(period).isEqualByComparingTo("2900");
		}
		assertThat(after.get("totalOrders").asLong() - before.get("totalOrders").asLong()).isEqualTo(4);
		assertThat(delta(before, after, "totalDiscountsGiven")).isEqualByComparingTo("100");
		assertThat(after.get("couponRedemptions").asLong() - before.get("couponRedemptions").asLong()).isEqualTo(1);
		assertThat(after.get("refunds").get("count").asLong() - before.get("refunds").get("count").asLong()).isEqualTo(1);
		assertThat(delta(before, after, "refunds", "amount")).isEqualByComparingTo("1000");
		assertThat(after.get("operations").get("awaitingPayment").asLong() - before.get("operations").get("awaitingPayment").asLong())
			.isEqualTo(1);
		assertThat(after.get("operations").get("avgHoursToShip").isNull()).as("an order has shipped").isFalse();

		long paidOrders = count("select count(*) from orders where payment_status = 'COMPLETED'");
		BigDecimal paidRevenue = new BigDecimal(after.get("revenue").get("allTime").asString());
		assertThat(new BigDecimal(after.get("averageOrderValue").asString()))
			.isEqualByComparingTo(paidRevenue.divide(BigDecimal.valueOf(paidOrders), 2, RoundingMode.HALF_UP));
		assertThat(after.get("ordersByStatus").has("CANCELLED")).isTrue();
		assertThat(after.get("revenueByPaymentMethod").findValuesAsString("paymentMethod")).contains("ONLINE", "COD");

		JsonNode states = api.get("/api/analytics/sales/orders-by-state", staff).json();
		assertShape(states, "List<StateOrderCountResponse>");
		assertThat(states.findValuesAsString("state")).contains("Kerala");
	}

	@Test
	void monthOverMonthComparesWithLastMonthsPaidRevenue() {
		String staff = people.manager().accessToken();
		LocalDate today = LocalDate.now(OrderNumbers.SHOP_ZONE);
		jdbc.sql("""
				insert into orders (id, order_number, user_id, status, subtotal, discount_amount, total, shipping_address_snapshot,
				  payment_status, payment_method, shipping_status, created_at, updated_at)
				values (?, ?, ?, 'DELIVERED', 500, 0, 500, '{}'::jsonb, 'COMPLETED', 'COD', 'DELIVERED', ?::timestamptz, now())""")
			.params(BaseEntity.newId(), "LM-" + UUID.randomUUID().toString().substring(0, 8), people.customer().id(),
					today.withDayOfMonth(1).minusDays(3).atStartOfDay(OrderNumbers.SHOP_ZONE).toOffsetDateTime().toString())
			.update();
		BigDecimal lastMonth = new BigDecimal(jdbc.sql("""
				select coalesce(sum(total), 0) from orders where payment_status = 'COMPLETED'
				 and created_at >= ?::timestamptz and created_at < ?::timestamptz""")
			.params(today.withDayOfMonth(1).minusMonths(1).atStartOfDay(OrderNumbers.SHOP_ZONE).toOffsetDateTime().toString(),
					today.withDayOfMonth(1).atStartOfDay(OrderNumbers.SHOP_ZONE).toOffsetDateTime().toString())
			.query(String.class).single());
		JsonNode revenue = sales(staff).get("revenue");
		BigDecimal thisMonth = new BigDecimal(revenue.get("thisMonth").asString());
		double expected = thisMonth.subtract(lastMonth).multiply(BigDecimal.valueOf(100)).divide(lastMonth, 1, RoundingMode.HALF_UP)
			.doubleValue();
		assertThat(revenue.get("monthOverMonthPct").asDouble()).isEqualTo(expected);
	}

	@Test
	void theTopListsAndTheTrendComeFromTheRefreshedViews() {
		String staff = people.manager().accessToken();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 90000, 10));
		Person buyer = people.customer();
		analytics.refreshViews();
		BigDecimal monthBefore = trendNow(staff);
		Shop.add(api, buyer.accessToken(), variant, 3);
		api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("ONLINE", null), buyer.accessToken());
		analytics.refreshViews();
		old();

		JsonNode products = api.get("/api/analytics/sales/top-products?limit=100", staff).json();
		assertShape(products, "List<TopProductResponse>");
		JsonNode mine = products.findParents("productVariantId").stream()
			.filter(node -> node.get("productVariantId").asLong() == variant).findFirst().orElseThrow();
		assertThat(mine.get("unitsSold").asLong()).isEqualTo(3);
		assertThat(new BigDecimal(mine.get("revenue").asString())).isEqualByComparingTo("270000");
		JsonNode customers = api.get("/api/analytics/sales/top-customers?limit=100", staff).json();
		assertShape(customers, "List<TopCustomerResponse>");
		assertThat(customers.findValuesAsString("userId")).contains(String.valueOf(buyer.id()));
		assertThat(trendNow(staff).subtract(monthBefore)).isEqualByComparingTo("270000");
		JsonNode trend = api.get("/api/analytics/sales/revenue-trend?months=36", staff).json();
		assertShape(trend, "List<RevenueTrendPoint>");

		assertThat(api.get("/api/analytics/sales/top-products?limit=0", staff).status()).isEqualTo(400);
		assertThat(api.get("/api/analytics/sales/revenue-trend?months=37", staff).status()).isEqualTo(400);
	}

	@Test
	void catalogFiguresAndLists() {
		String staff = people.manager().accessToken();
		JsonNode before = catalog(staff);
		long product = Shop.product(api, staff, 100, 3);
		long low = api.post("/api/products/" + product + "/variants", Map.of("size", "S", "stockQuantity", 2, "restockLevel", 5), staff)
			.json().get("id").asLong();
		api.post("/api/products/" + product + "/variants", Map.of("size", "M", "stockQuantity", 0), staff);
		api.post("/api/products/" + product + "/reviews", Map.of("rating", 5), people.customer().accessToken());
		api.post("/api/wishlist/items", Map.of("productVariantId", low), people.customer().accessToken());
		JsonNode after = catalog(staff);
		assertShape(after, "CatalogAnalyticsResponse");
		assertThat(after.get("counts").get("products").asLong() - before.get("counts").get("products").asLong()).isEqualTo(1);
		// the default variant steps aside when real ones come: +2 active variants
		assertThat(after.get("counts").get("variants").asLong() - before.get("counts").get("variants").asLong()).isEqualTo(2);
		assertThat(delta(before, after, "inventory", "totalValue")).isEqualByComparingTo("200");
		assertThat(after.get("inventory").get("lowStock").asLong() - before.get("inventory").get("lowStock").asLong()).isEqualTo(1);
		assertThat(after.get("inventory").get("outOfStock").asLong() - before.get("inventory").get("outOfStock").asLong()).isEqualTo(1);
		assertThat(after.get("totalReviews").asLong() - before.get("totalReviews").asLong()).isEqualTo(1);

		JsonNode lowStock = api.get("/api/analytics/catalog/low-stock?limit=100", staff).json();
		assertShape(lowStock, "List<LowStockItemResponse>");
		assertThat(lowStock.findValuesAsString("variantId")).contains(String.valueOf(low));
		JsonNode rated = api.get("/api/analytics/catalog/top-rated?limit=100", staff).json();
		assertShape(rated, "List<TopRatedProductResponse>");
		assertThat(rated.findValuesAsString("productId")).contains(String.valueOf(product));
		JsonNode wished = api.get("/api/analytics/catalog/most-wishlisted?limit=100", staff).json();
		assertShape(wished, "List<MostWishlistedResponse>");
		assertThat(wished.findValuesAsString("productVariantId")).contains(String.valueOf(low));
	}

	@Test
	void customerFiguresAreForAdminsOnly() {
		String admin = people.admin().accessToken();
		JsonNode before = customers(admin);
		people.customer();
		JsonNode after = customers(admin);
		assertShape(after, "CustomerAnalyticsResponse");
		assertThat(after.get("totalUsers").asLong() - before.get("totalUsers").asLong()).isEqualTo(1);
		assertThat(after.get("totalCustomers").asLong() - before.get("totalCustomers").asLong()).isEqualTo(1);
		assertThat(after.get("newThisMonth").asLong() - before.get("newThisMonth").asLong()).isEqualTo(1);
		assertThat(after.get("usersByRole").get("CUSTOMER").asLong()).isEqualTo(after.get("totalCustomers").asLong());
		assertThat(api.get("/api/analytics/customers", people.manager().accessToken()).status()).isEqualTo(403);
		assertThat(api.get("/api/analytics/sales", people.customer().accessToken()).status()).isEqualTo(403);
	}

	@Test
	void answersAreCachedForAMinute() {
		String staff = people.manager().accessToken();
		BigDecimal first = new BigDecimal(sales(staff).get("revenue").get("allTime").asString());
		long variant = Shop.variantOf(api, Shop.product(api, staff, 10, 5));
		order("ONLINE", null, variant, 1, "Goa");
		JsonNode cached = api.get("/api/analytics/sales", staff).json();
		assertThat(new BigDecimal(cached.get("revenue").get("allTime").asString())).as("still the cached answer").isEqualByComparingTo(first);
	}

	private long order(String method, String coupon, long variant, int quantity, String state) {
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, quantity);
		Map<String, Object> body = new HashMap<>(CheckoutTests.checkout(method, coupon));
		Map<String, Object> address = new HashMap<>(CheckoutTests.address());
		address.put("state", state);
		body.put("shippingAddress", address);
		return api.post(CheckoutTests.ORDERS, body, token).json().get("id").asLong();
	}

	private BigDecimal trendNow(String staff) {
		old();
		String month = YearMonth.now(OrderNumbers.SHOP_ZONE).toString();
		return api.get("/api/analytics/sales/revenue-trend?months=1", staff).json().findParents("month").stream()
			.filter(point -> point.get("month").asString().equals(month))
			.map(point -> new BigDecimal(point.get("revenue").asString()))
			.findFirst().orElse(BigDecimal.ZERO);
	}

	private JsonNode sales(String token) {
		old();
		return api.get("/api/analytics/sales", token).json();
	}

	private JsonNode catalog(String token) {
		old();
		return api.get("/api/analytics/catalog", token).json();
	}

	private JsonNode customers(String token) {
		old();
		return api.get("/api/analytics/customers", token).json();
	}

	/** The dashboards are one cache group: counting it up makes every cached answer old. */
	private void old() {
		caches.getCache(CacheNames.ANALYTICS_SALES).clear();
	}

	private long count(String sql) {
		return jdbc.sql(sql).query(Long.class).single();
	}

	private static BigDecimal delta(JsonNode before, JsonNode after, String... path) {
		JsonNode a = after;
		JsonNode b = before;
		for (String step : path) {
			a = a.get(step);
			b = b.get(step);
		}
		return new BigDecimal(a.asString()).subtract(new BigDecimal(b.asString()));
	}

}
