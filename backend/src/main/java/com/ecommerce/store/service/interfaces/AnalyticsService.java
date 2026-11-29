package com.ecommerce.store.service.interfaces;

import java.util.List;
import com.ecommerce.store.dto.response.CatalogAnalyticsResponse;
import com.ecommerce.store.dto.response.CustomerAnalyticsResponse;
import com.ecommerce.store.dto.response.LowStockItemResponse;
import com.ecommerce.store.dto.response.MostWishlistedResponse;
import com.ecommerce.store.dto.response.RevenueTrendPoint;
import com.ecommerce.store.dto.response.SalesAnalyticsResponse;
import com.ecommerce.store.dto.response.StateOrderCountResponse;
import com.ecommerce.store.dto.response.TopCustomerResponse;
import com.ecommerce.store.dto.response.TopProductResponse;
import com.ecommerce.store.dto.response.TopRatedProductResponse;

/**
 * The dashboards (BUSINESS-RULES section 6), read across modules with read-only SQL (ADR-0007) and cached for 60
 * seconds. Days, weeks, months and years are the shop's, in Asia/Kolkata. Limits are 1 to 100, months 1 to 36.
 */
public interface AnalyticsService {

	SalesAnalyticsResponse sales();

	List<RevenueTrendPoint> revenueTrend(int months);

	List<TopProductResponse> topProducts(int limit);

	List<TopCustomerResponse> topCustomers(int limit);

	List<StateOrderCountResponse> ordersByState();

	CatalogAnalyticsResponse catalog();

	List<LowStockItemResponse> lowStock(int limit);

	List<TopRatedProductResponse> topRated(int limit);

	List<MostWishlistedResponse> mostWishlisted(int limit);

	CustomerAnalyticsResponse customers();

	/** The top lists and the trend; every 2 minutes where jobs run, one copy at a time. */
	void refreshViews();

}
