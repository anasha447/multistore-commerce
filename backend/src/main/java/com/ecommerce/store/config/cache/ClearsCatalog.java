package com.ecommerce.store.config.cache;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.cache.annotation.CacheEvict;

/** On a catalog or promotion write: after the commit, every cached catalog answer is old. Not on a write that fails. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@CacheEvict(cacheNames = { CacheNames.CATEGORY, CacheNames.CATEGORY_LISTS, CacheNames.PRODUCT, CacheNames.PRODUCT_PAGES,
		CacheNames.VARIANTS, CacheNames.VARIANT, CacheNames.IMAGES,
		CacheNames.DISCOUNTS, CacheNames.DISCOUNT }, allEntries = true)
public @interface ClearsCatalog {

}
