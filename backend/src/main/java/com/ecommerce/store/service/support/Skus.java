package com.ecommerce.store.service.support;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * How a SKU starts (BUSINESS-RULES section 2): a product code, then colour and size. The variant service adds
 * -01, -02, ... until the SKU is free.
 */
public final class Skus {

	private Skus() {
	}

	/** VENOM ATLAS HELMET, Black, XL gives VAH-BLA-XL. */
	public static String start(String productName, String color, String size) {
		StringBuilder start = new StringBuilder(productCode(productName));
		part(color).ifPresent(code -> start.append('-').append(code));
		part(size).ifPresent(code -> start.append('-').append(code));
		return start.toString();
	}

	public static String numbered(String start, int number) {
		return start + "-" + String.format(Locale.ROOT, "%02d", number);
	}

	/** Initials of two or more words (at most 4), else the first 4 letters or digits, else SKU. */
	static String productCode(String name) {
		String[] words = Arrays.stream(name.split("[^\\p{L}\\p{N}]+")).filter(word -> !word.isEmpty()).toArray(String[]::new);
		String code = (words.length >= 2)
				? Arrays.stream(words).limit(4).map(word -> word.substring(0, word.offsetByCodePoints(0, 1)))
					.collect(Collectors.joining())
				: first(String.join("", words), 4);
		return code.isEmpty() ? "SKU" : code.toUpperCase(Locale.ROOT);
	}

	private static java.util.Optional<String> part(String value) {
		String code = (value == null) ? "" : first(value.replaceAll("[^\\p{L}\\p{N}]", ""), 3);
		return code.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(code.toUpperCase(Locale.ROOT));
	}

	private static String first(String text, int count) {
		return text.codePoints().limit(count).collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
			.toString();
	}

}
