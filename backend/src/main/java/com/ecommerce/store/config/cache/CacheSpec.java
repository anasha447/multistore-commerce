package com.ecommerce.store.config.cache;

import java.time.Duration;

import tools.jackson.databind.JavaType;

/**
 * One cache: what it holds and for how long. Caches of a group are cleared together, by counting the
 * group's generation up: old entries are never read again and expire by themselves. Entries holding prices
 * live at most until the next discount starts or ends.
 */
record CacheSpec(String name, Duration lifetime, JavaType type, String group, boolean prices) {

	CacheSpec(String name, Duration lifetime, JavaType type) {
		this(name, lifetime, type, null, false);
	}

	CacheSpec(String name, Duration lifetime, JavaType type, String group) {
		this(name, lifetime, type, group, false);
	}

	CacheSpec withPrices() {
		return new CacheSpec(name, lifetime, type, group, true);
	}

}
