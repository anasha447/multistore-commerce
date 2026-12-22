package com.ecommerce.store.service.impl.cart;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.SqlCounter;
import com.ecommerce.store.service.interfaces.cart.PricingService;
import com.ecommerce.store.service.support.Pricing.Line;
import com.ecommerce.store.service.support.Pricing.Quote;
import com.ecommerce.store.service.support.Pricing.QuotedLine;

@IntegrationTest
class PricingServiceTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private PricingService pricing;

	@Autowired
	private SqlCounter sql;

	@Test
	void aBasketIsPricedFromTheRowsWithTheBestDiscountOfTheProductOrItsCategories() {
		String staff = people.manager().accessToken();
		long top = category(staff, null);
		long child = category(staff, top);
		long tea = product(staff, child, 100);
		long cup = product(staff, child, 40);
		long gone = product(staff, child, 10);
		long teaDefault = defaultVariant(tea);
		long goneDefault = defaultVariant(gone);
		discount(staff, "categoryId", top, "PERCENTAGE", 10);
		discount(staff, "productId", tea, "FIXED_AMOUNT", 15);
		long large = variant(staff, tea, "500g", 180);
		api.delete("/api/products/" + gone, staff);

		Quote quote = pricing.quote(List.of(new Line(teaDefault, 2), new Line(large, 1), new Line(defaultVariant(cup), 3),
				new Line(goneDefault, 1), new Line(1_000_000_000_000_001L, 1), new Line(large, 1)));
		assertThat(quote.lines()).extracting(QuotedLine::unitPrice)
			.as("the default steps aside but keeps its price")
			.containsExactly(money("85.00"), money("162.00"), money("36.00"), money("9.00"), null);
		assertThat(quote.lines()).extracting(QuotedLine::available).containsExactly(false, true, true, false, false);
		assertThat(quote.lines().get(1).quantity()).as("merged").isEqualTo(2);
		assertThat(quote.subtotal()).isEqualTo("432.00");
	}

	@Test
	void aBiggerBasketNeedsNoMoreStatements() {
		String staff = people.manager().accessToken();
		long category = category(staff, null);
		discount(staff, "categoryId", category, "PERCENTAGE", 5);
		List<Line> lines = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			long product = product(staff, (i % 2 == 0) ? category : category(staff, category), 10 + i);
			lines.add(new Line(defaultVariant(product), 1 + i % 3));
		}
		int one = sql.during(() -> pricing.quote(lines.subList(0, 1)));
		int twelve = sql.during(() -> assertThat(pricing.quote(lines).lines()).hasSize(12));
		assertThat(twelve).isEqualTo(one).isLessThanOrEqualTo(4);
	}

	private static java.math.BigDecimal money(String amount) {
		return new java.math.BigDecimal(amount);
	}

	private long category(String staff, Long parent) {
		Map<String, Object> body = new HashMap<>(Map.of("name", "Mate", "slug", "c-" + UUID.randomUUID(), "displayOrder", 0));
		if (parent != null) {
			body.put("parentId", parent);
		}
		return api.post("/api/categories", body, staff).json().get("id").asLong();
	}

	private long product(String staff, long category, int price) {
		return api.post("/api/products", Map.of("categoryId", category, "name", "Yerba", "slug", "p-" + UUID.randomUUID(),
				"basePrice", price), staff).json().get("id").asLong();
	}

	private long variant(String staff, long product, String size, int price) {
		return api.post("/api/products/" + product + "/variants", Map.of("size", size, "priceOverride", price, "stockQuantity", 1),
				staff).json().get("id").asLong();
	}

	private long defaultVariant(long product) {
		return api.get("/api/products/" + product + "/variants", null).json().get(0).get("id").asLong();
	}

	private void discount(String staff, String target, long id, String type, int value) {
		api.post("/api/discounts", Map.of(target, id, "type", type, "value", value, "validFrom", "2026-01-01T00:00:00Z",
				"validTo", "2099-01-01T00:00:00Z"), staff);
	}

}
