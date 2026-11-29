package com.ecommerce.store.config;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.type.TypeFactory;

import com.ecommerce.store.dto.response.AddressResponse;
import com.ecommerce.store.dto.response.CartLines;
import com.ecommerce.store.dto.response.CategoryResponse;
import com.ecommerce.store.dto.response.DiscountResponse;
import com.ecommerce.store.dto.response.ProductImageResponse;
import com.ecommerce.store.dto.response.ProductPage;
import com.ecommerce.store.dto.response.ProductResponse;
import com.ecommerce.store.dto.response.ProductVariantResponse;
import com.ecommerce.store.dto.response.ReviewPage;
import com.ecommerce.store.dto.response.ReviewSummaryResponse;
import com.ecommerce.store.dto.response.VariantPriceStockResponse;
import com.ecommerce.store.dto.response.UserResponse;
import com.ecommerce.store.dto.response.WishlistResponse;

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
				new CacheSpec(CacheNames.WISHLIST, Duration.ofMinutes(10), t.constructType(WishlistResponse.class)),
				new CacheSpec(CacheNames.CART, Duration.ofMinutes(10), t.constructType(CartLines.class)),
				new CacheSpec(CacheNames.STOCK, Duration.ofSeconds(30), t.constructType(Integer.class))));
	}

}
