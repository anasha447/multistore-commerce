package com.ecommerce.store.controller.analytics;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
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
import com.ecommerce.store.service.interfaces.analytics.AnalyticsService;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
class AnalyticsController {

	private final AnalyticsService analyticsService;

	@GetMapping("/sales")
	SalesAnalyticsResponse sales() {
		return analyticsService.sales();
	}

	@GetMapping("/sales/revenue-trend")
	List<RevenueTrendPoint> revenueTrend(@RequestParam(defaultValue = "12") int months) {
		return analyticsService.revenueTrend(months);
	}

	@GetMapping("/sales/top-products")
	List<TopProductResponse> topProducts(@RequestParam(defaultValue = "10") int limit) {
		return analyticsService.topProducts(limit);
	}

	@GetMapping("/sales/top-customers")
	List<TopCustomerResponse> topCustomers(@RequestParam(defaultValue = "10") int limit) {
		return analyticsService.topCustomers(limit);
	}

	@GetMapping("/sales/orders-by-state")
	List<StateOrderCountResponse> ordersByState() {
		return analyticsService.ordersByState();
	}

	@GetMapping("/catalog")
	CatalogAnalyticsResponse catalog() {
		return analyticsService.catalog();
	}

	@GetMapping("/catalog/low-stock")
	List<LowStockItemResponse> lowStock(@RequestParam(defaultValue = "20") int limit) {
		return analyticsService.lowStock(limit);
	}

	@GetMapping("/catalog/top-rated")
	List<TopRatedProductResponse> topRated(@RequestParam(defaultValue = "10") int limit) {
		return analyticsService.topRated(limit);
	}

	@GetMapping("/catalog/most-wishlisted")
	List<MostWishlistedResponse> mostWishlisted(@RequestParam(defaultValue = "10") int limit) {
		return analyticsService.mostWishlisted(limit);
	}

	@GetMapping("/customers")
	CustomerAnalyticsResponse customers() {
		return analyticsService.customers();
	}

}
