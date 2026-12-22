package com.ecommerce.store.service.support;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * Order numbers (CHECKOUT-AND-ORDERS section 6): the store's first two letters, the shop's date, and six random
 * Crockford base-32 characters, as in MA261129-7K3QXZ. About a billion per day, so a collision is rare; the
 * caller tries again, and a unique index has the last word.
 */
public final class OrderNumbers {

	/** Crockford base 32: no I, L, O or U, so nothing is misread when said aloud. */
	static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

	public static final ZoneId SHOP_ZONE = ZoneId.of("Asia/Kolkata");

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyMMdd").withZone(SHOP_ZONE);

	private static final RandomGenerator RANDOM = new SecureRandom();

	private OrderNumbers() {
	}

	public static String next(String storeId, Instant now) {
		return next(storeId, now, RANDOM);
	}

	static String next(String storeId, Instant now, RandomGenerator random) {
		StringBuilder number = new StringBuilder(storeId.substring(0, 2).toUpperCase(Locale.ROOT)).append(DAY.format(now)).append('-');
		for (int i = 0; i < 6; i++) {
			number.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
		}
		return number.toString();
	}

}
