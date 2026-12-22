package com.ecommerce.store.config.cache;

public final class CacheNames {

	public static final String ME = "me";

	public static final String ADDRESSES = "addresses";

	public static final String CATEGORY = "category";

	public static final String CATEGORY_LISTS = "category-lists";

	public static final String PRODUCT = "product";

	public static final String PRODUCT_PAGES = "product-pages";

	public static final String VARIANTS = "variants";

	public static final String VARIANT = "variant";

	public static final String IMAGES = "images";

	public static final String DISCOUNTS = "discounts";

	public static final String DISCOUNT = "discount";

	public static final String REVIEWS = "reviews";

	public static final String REVIEW_SUMMARY = "review-summary";

	/** Dashboards: 60 seconds, cleared by time only (CACHING.md). */
	public static final String ANALYTICS_SALES = "analytics-sales";

	public static final String ANALYTICS_TREND = "analytics-trend";

	public static final String ANALYTICS_TOP_PRODUCTS = "analytics-top-products";

	public static final String ANALYTICS_TOP_CUSTOMERS = "analytics-top-customers";

	public static final String ANALYTICS_STATES = "analytics-states";

	public static final String ANALYTICS_CATALOG = "analytics-catalog";

	public static final String ANALYTICS_LOW_STOCK = "analytics-low-stock";

	public static final String ANALYTICS_TOP_RATED = "analytics-top-rated";

	public static final String ANALYTICS_WISHLISTED = "analytics-wishlisted";

	public static final String ANALYTICS_CUSTOMERS = "analytics-customers";

	/** An account's wishlist. */
	public static final String WISHLIST = "wishlist";

	/** An account's cart lines, without prices or stock. */
	public static final String CART = "cart";

	/** Stock apart from the catalog: it changes with every order (CACHING.md, why stock is separate). */
	public static final String STOCK = "stock";

	private CacheNames() {
	}

}
