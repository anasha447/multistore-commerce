package com.ecommerce.store.service.impl.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.response.analytics.CatalogAnalyticsResponse;
import com.ecommerce.store.dto.response.analytics.CustomerAnalyticsResponse;
import com.ecommerce.store.dto.response.analytics.LowStockItemResponse;
import com.ecommerce.store.dto.response.analytics.MostWishlistedResponse;
import com.ecommerce.store.dto.response.analytics.RevenueTrendPoint;
import com.ecommerce.store.dto.response.analytics.SalesAnalyticsResponse;
import com.ecommerce.store.dto.response.analytics.StateOrderCountResponse;
import com.ecommerce.store.dto.response.analytics.TopCustomerResponse;
import com.ecommerce.store.dto.response.analytics.TopProductResponse;
import com.ecommerce.store.dto.response.analytics.TopRatedProductResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.repository.analytics.AnalyticsRepository;
import com.ecommerce.store.service.interfaces.analytics.AnalyticsService;
import com.ecommerce.store.service.support.OrderNumbers;

/** A refused limit throws inside the cached call, so nothing is stored for it. */
@Service
@RequiredArgsConstructor
class AnalyticsServiceImpl implements AnalyticsService {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private final AnalyticsRepository analytics;

	private final Clock clock;

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_SALES, key = "'sales'", sync = true)
	@Transactional(readOnly = true)
	public SalesAnalyticsResponse sales() {
		LocalDate today = LocalDate.ofInstant(clock.instant(), OrderNumbers.SHOP_ZONE);
		LocalDate month = today.withDayOfMonth(1);
		AnalyticsRepository.PaidFigures paid = analytics.paidFigures(start(today), start(today.with(DayOfWeek.MONDAY)), start(month),
				start(month.minusMonths(1)), start(today.withDayOfYear(1)));
		Map<String, Long> byStatus = analytics.ordersByStatus();
		AnalyticsRepository.Refunds refunds = analytics.refunds();
		List<SalesAnalyticsResponse.PaymentMethodRevenue> byMethod = analytics.paidByMethod()
			.stream()
			.map(row -> new SalesAnalyticsResponse.PaymentMethodRevenue(row.method(), row.orders(), money(row.revenue())))
			.toList();
		BigDecimal average = (paid.orders() == 0) ? money(BigDecimal.ZERO)
				: paid.allTime().divide(BigDecimal.valueOf(paid.orders()), 2, RoundingMode.HALF_UP);
		Double change = (paid.lastMonth().signum() == 0) ? null
				: paid.month().subtract(paid.lastMonth()).multiply(HUNDRED).divide(paid.lastMonth(), 1, RoundingMode.HALF_UP).doubleValue();
		Double hours = analytics.averageHoursToShip().map(value -> value.setScale(1, RoundingMode.HALF_UP).doubleValue()).orElse(null);
		return new SalesAnalyticsResponse(
				new SalesAnalyticsResponse.Revenue(money(paid.today()), money(paid.week()), money(paid.month()), money(paid.year()),
						money(paid.allTime()), change),
				byStatus.values().stream().mapToLong(Long::longValue).sum(), byStatus, average, money(paid.discounts()), paid.withCoupon(),
				new SalesAnalyticsResponse.Refunds(refunds.count(), money(refunds.amount())), byMethod,
				new SalesAnalyticsResponse.Operations(byStatus.getOrDefault("PENDING", 0L), byStatus.getOrDefault("PAID", 0L),
						hours));
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_TREND, key = "#months", sync = true)
	@Transactional(readOnly = true)
	public List<RevenueTrendPoint> revenueTrend(int months) {
		check("months", months, 36);
		YearMonth from = YearMonth.from(LocalDate.ofInstant(clock.instant(), OrderNumbers.SHOP_ZONE)).minusMonths(months - 1L);
		return analytics.revenueTrend(from.toString()).stream().map(point -> new RevenueTrendPoint(point.month(), money(point.revenue())))
			.toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_TOP_PRODUCTS, key = "#limit", sync = true)
	@Transactional(readOnly = true)
	public List<TopProductResponse> topProducts(int limit) {
		check("limit", limit, 100);
		return analytics.topProducts(limit)
			.stream()
			.map(row -> new TopProductResponse(row.variantId(), row.sku(), row.name(), row.unitsSold(), money(row.revenue())))
			.toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_TOP_CUSTOMERS, key = "#limit", sync = true)
	@Transactional(readOnly = true)
	public List<TopCustomerResponse> topCustomers(int limit) {
		check("limit", limit, 100);
		return analytics.topCustomers(limit)
			.stream()
			.map(row -> new TopCustomerResponse(row.userId(), row.orders(), money(row.totalSpent())))
			.toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_STATES, key = "'states'", sync = true)
	@Transactional(readOnly = true)
	public List<StateOrderCountResponse> ordersByState() {
		return analytics.ordersByState().stream().map(row -> new StateOrderCountResponse(row.state(), row.orders())).toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_CATALOG, key = "'catalog'", sync = true)
	@Transactional(readOnly = true)
	public CatalogAnalyticsResponse catalog() {
		AnalyticsRepository.ActiveCounts counts = analytics.activeCounts();
		AnalyticsRepository.Inventory stock = analytics.inventory();
		AnalyticsRepository.Promotions promotions = analytics.activePromotions(clock.instant());
		return new CatalogAnalyticsResponse(new CatalogAnalyticsResponse.Counts(counts.products(), counts.variants(), counts.categories()),
				new CatalogAnalyticsResponse.Inventory(money(stock.value()), stock.low(), stock.out()), analytics.reviews(),
				new CatalogAnalyticsResponse.Promotions(promotions.coupons(), promotions.discounts()));
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_LOW_STOCK, key = "#limit", sync = true)
	@Transactional(readOnly = true)
	public List<LowStockItemResponse> lowStock(int limit) {
		check("limit", limit, 100);
		return analytics.lowStock(limit)
			.stream()
			.map(row -> new LowStockItemResponse(row.variantId(), row.sku(), row.quantity(), row.restockLevel()))
			.toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_TOP_RATED, key = "#limit", sync = true)
	@Transactional(readOnly = true)
	public List<TopRatedProductResponse> topRated(int limit) {
		check("limit", limit, 100);
		return analytics.topRated(limit)
			.stream()
			.map(row -> new TopRatedProductResponse(row.productId(), row.name(), row.rating(), row.reviews()))
			.toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_WISHLISTED, key = "#limit", sync = true)
	@Transactional(readOnly = true)
	public List<MostWishlistedResponse> mostWishlisted(int limit) {
		check("limit", limit, 100);
		return analytics.mostWishlisted(limit)
			.stream()
			.map(row -> new MostWishlistedResponse(row.variantId(), row.sku(), row.count()))
			.toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.ANALYTICS_CUSTOMERS, key = "'customers'", sync = true)
	@Transactional(readOnly = true)
	public CustomerAnalyticsResponse customers() {
		LocalDate today = LocalDate.ofInstant(clock.instant(), OrderNumbers.SHOP_ZONE);
		AnalyticsRepository.Accounts accounts = analytics.accounts(start(today.withDayOfMonth(1)), start(today.withDayOfYear(1)));
		Map<String, Long> byRole = analytics.accountsByRole();
		return new CustomerAnalyticsResponse(accounts.all(), byRole.getOrDefault("CUSTOMER", 0L), accounts.sinceMonth(), accounts.sinceYear(),
				byRole);
	}

	@Override
	@Scheduled(fixedDelayString = "PT2M", initialDelayString = "PT1M")
	@Transactional
	public void refreshViews() {
		if (analytics.lockViews()) {
			analytics.refreshViews();
		}
	}

	private static Instant start(LocalDate day) {
		return day.atStartOfDay(OrderNumbers.SHOP_ZONE).toInstant();
	}

	private static BigDecimal money(BigDecimal amount) {
		return amount.setScale(2, RoundingMode.HALF_UP);
	}

	private static void check(String name, int value, int most) {
		if (value < 1 || value > most) {
			throw ApiException.badRequest(name + " must be between 1 and " + most);
		}
	}

}
