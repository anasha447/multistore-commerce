package com.ecommerce.store.service.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SkusTests {

	@ParameterizedTest
	@CsvSource(nullValues = "-", value = {
			"VENOM ATLAS HELMET, -, -, VAH",
			"Venom Atlas Helmet, Black, XL, VAH-BLA-XL",
			"yerba mate classic blend tin, -, -, YMCB",
			"Matessa, -, -, MATE",
			"Gourd, Natural, 250 ml, GOUR-NAT-250",
			"Ma, -, -, MA",
			"--- !!, -, -, SKU",
			"Bombilla Pro, Silver/Gold, -, BP-SIL",
			"Té verde, -, -, TV" })
	void startsWithTheProductCodeThenColourThenSize(String name, String color, String size, String expected) {
		assertThat(Skus.start(name, color, size)).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({ "VAH, 1, VAH-01", "VAH, 12, VAH-12", "VAH, 100, VAH-100" })
	void numbersFromOne(String start, int number, String expected) {
		assertThat(Skus.numbered(start, number)).isEqualTo(expected);
	}

}
