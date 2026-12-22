package com.ecommerce.store.config.cache;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.type.TypeFactory;

import com.ecommerce.store.config.StoreProperties;
import com.ecommerce.store.dto.response.account.AddressResponse;
import com.ecommerce.store.dto.response.account.UserResponse;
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
import com.ecommerce.store.dto.response.cart.CartLines;
import com.ecommerce.store.dto.response.catalog.CategoryResponse;
import com.ecommerce.store.dto.response.catalog.ProductImageResponse;
import com.ecommerce.store.dto.response.catalog.ProductPage;
import com.ecommerce.store.dto.response.catalog.ProductResponse;
import com.ecommerce.store.dto.response.catalog.ProductVariantResponse;
import com.ecommerce.store.dto.response.catalog.VariantPriceStockResponse;
import com.ecommerce.store.dto.response.engagement.ReviewPage;
import com.ecommerce.store.dto.response.engagement.ReviewSummaryResponse;
import com.ecommerce.store.dto.response.engagement.WishlistResponse;
import com.ecommerce.store.dto.response.promotion.DiscountResponse;

/** Outside transactions: a cached answer needs no connection, and clearing waits for the commit. */
@Configuration
@EnableCaching(order = 0)
class CacheConfig {

	@Bean
	StoreCacheManager cacheManager(RedisConnectionFactory connections, StringRedisTemplate redis, RedisGuard guard,
			StoreProperties store, ObjectProvider<PriceHorizon> horizon) {
		TypeFactory types = TypeFactory.createDefaultInstance();
		TypeFactory t = types;
		Duration tenMinutes = Duration.ofMinutes(10);
		Duration minute = Duration.ofSeconds(60);
		// one group: a catalog write counts its generation up and every catalog entry is old at once
		String catalog = "catalog";
		return new StoreCacheManager(connections, redis, guard, store.id(), () -> horizon.getObject().left(), List.of(
				new CacheSpec(CacheNames.ME, Duration.ofMinutes(5), t.constructType(UserResponse.class)),
				new CacheSpec(CacheNames.ADDRESSES, Duration.ofMinutes(5), t.constructCollectionType(List.class, AddressResponse.class)),
				new CacheSpec(CacheNames.CATEGORY, Duration.ofHours(1), t.constructType(CategoryResponse.class), catalog),
				new CacheSpec(CacheNames.CATEGORY_LISTS, Duration.ofHours(1), t.constructCollectionType(List.class, CategoryResponse.class),
						catalog),
				new CacheSpec(CacheNames.PRODUCT, tenMinutes, t.constructType(ProductResponse.class), catalog),
				new CacheSpec(CacheNames.PRODUCT_PAGES, tenMinutes, t.constructType(ProductPage.class), catalog),
				new CacheSpec(CacheNames.VARIANTS, tenMinutes, t.constructCollectionType(List.class, ProductVariantResponse.class), catalog)
					.withPrices(),
				new CacheSpec(CacheNames.VARIANT, tenMinutes, t.constructType(VariantPriceStockResponse.class), catalog).withPrices(),
				new CacheSpec(CacheNames.IMAGES, tenMinutes, t.constructCollectionType(List.class, ProductImageResponse.class), catalog),
				new CacheSpec(CacheNames.DISCOUNTS, tenMinutes, t.constructCollectionType(List.class, DiscountResponse.class), catalog)
					.withPrices(),
				new CacheSpec(CacheNames.DISCOUNT, tenMinutes, t.constructType(DiscountResponse.class), catalog),
				// reviews: one group, cleared by any review change
				new CacheSpec(CacheNames.REVIEWS, Duration.ofMinutes(5), t.constructType(ReviewPage.class), "reviews"),
				new CacheSpec(CacheNames.REVIEW_SUMMARY, Duration.ofMinutes(5), t.constructType(ReviewSummaryResponse.class), "reviews"),
				// dashboards: one group, so tests can make them old; in use they expire after 60 s
				new CacheSpec(CacheNames.ANALYTICS_SALES, minute, t.constructType(SalesAnalyticsResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_TREND, minute, list(t, RevenueTrendPoint.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_TOP_PRODUCTS, minute, list(t, TopProductResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_TOP_CUSTOMERS, minute, list(t, TopCustomerResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_STATES, minute, list(t, StateOrderCountResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_CATALOG, minute, t.constructType(CatalogAnalyticsResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_LOW_STOCK, minute, list(t, LowStockItemResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_TOP_RATED, minute, list(t, TopRatedProductResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_WISHLISTED, minute, list(t, MostWishlistedResponse.class), "analytics"),
				new CacheSpec(CacheNames.ANALYTICS_CUSTOMERS, minute, t.constructType(CustomerAnalyticsResponse.class), "analytics"),
				new CacheSpec(CacheNames.WISHLIST, Duration.ofMinutes(10), t.constructType(WishlistResponse.class)),
				new CacheSpec(CacheNames.CART, Duration.ofMinutes(10), t.constructType(CartLines.class)),
				new CacheSpec(CacheNames.STOCK, Duration.ofSeconds(30), t.constructType(Integer.class))));
	}

	private static tools.jackson.databind.JavaType list(TypeFactory types, Class<?> element) {
		return types.constructCollectionType(List.class, element);
	}

}
