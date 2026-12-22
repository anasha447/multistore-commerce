package com.ecommerce.store.controller.fulfilment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Matessa has no maker: the Print on demand endpoints answer as if they were not there (ADR-0024). */
@IntegrationTest
class FulfilmentSkuOffTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Test
	void withQikinkOffEveryCallIsNotFound() {
		String admin = people.admin().accessToken();
		long product = Shop.product(api, admin, 500, 1);
		long variant = Shop.variantOf(api, product);
		assertThat(api.get("/api/fulfilment/products", admin).status()).isEqualTo(404);
		assertThat(api.get("/api/fulfilment/products/" + product, admin).status()).isEqualTo(404);
		assertThat(api.put("/api/variants/" + variant + "/fulfilment", Map.of("qikinkSku", "QK-1"), admin).status()).isEqualTo(404);
		assertThat(api.delete("/api/variants/" + variant + "/fulfilment", admin).status()).isEqualTo(404);
	}

}
