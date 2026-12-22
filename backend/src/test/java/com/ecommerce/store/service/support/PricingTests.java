package com.ecommerce.store.service.support;

import static com.ecommerce.store.model.enums.DiscountType.FIXED_AMOUNT;
import static com.ecommerce.store.model.enums.DiscountType.PERCENTAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.ecommerce.store.model.enums.DiscountType;
import com.ecommerce.store.service.support.Pricing.Line;
import com.ecommerce.store.service.support.Pricing.Priced;
import com.ecommerce.store.service.support.Pricing.Quote;
import com.ecommerce.store.service.support.Pricing.QuotedLine;
import com.ecommerce.store.service.support.Pricing.Reduction;

/** One test per rule of CHECKOUT-AND-ORDERS section 1. */
class PricingTests {

	@Test
	void withoutDiscountsTheEffectivePriceIsTheListPrice() {
		assertThat(Pricing.effective(new BigDecimal("450"), List.of())).isEqualTo("450.00");
	}

	@Test
	void onlyTheSingleBestDiscountCountsNeverTwoTogether() {
		BigDecimal price = Pricing.effective(new BigDecimal("1000.00"), List.of(off(PERCENTAGE, "10"), off(FIXED_AMOUNT, "150"),
				off(PERCENTAGE, "12")));
		assertThat(price).isEqualTo("850.00");
	}

	@Test
	void aPercentageReductionIsRoundedHalfUpBeforeItIsTakenOff() {
		// 15% of 99.99 is 14.9985, rounded to 15.00
		assertThat(Pricing.effective(new BigDecimal("99.99"), List.of(off(PERCENTAGE, "15")))).isEqualTo("84.99");
		// 12.5% of 10.10 is 1.2625, rounded to 1.26
		assertThat(Pricing.effective(new BigDecimal("10.10"), List.of(off(PERCENTAGE, "12.5")))).isEqualTo("8.84");
	}

	@Test
	void aPriceNeverGoesBelowZero() {
		assertThat(Pricing.effective(new BigDecimal("40"), List.of(off(FIXED_AMOUNT, "55")))).isEqualTo("0.00");
		assertThat(Pricing.effective(new BigDecimal("40"), List.of(off(PERCENTAGE, "100")))).isEqualTo("0.00");
	}

	@Test
	void theSubtotalIsEveryEffectivePriceTimesItsQuantity() {
		Quote quote = Pricing.quote(List.of(new Line(1L, 2), new Line(2L, 3)),
				Map.of(1L, priced(1L, "100.00", true, off(PERCENTAGE, "10")), 2L, priced(2L, "33.33", true)));
		assertThat(quote.lines()).extracting(QuotedLine::lineTotal).containsExactly(new BigDecimal("180.00"), new BigDecimal("99.99"));
		assertThat(quote.subtotal()).isEqualTo("279.99");
	}

	@Test
	void linesForTheSameVariantAreMergedFirstInTheOrderFirstSeen() {
		Quote quote = Pricing.quote(List.of(new Line(2L, 1), new Line(1L, 4), new Line(2L, 5)),
				Map.of(1L, priced(1L, "10", true), 2L, priced(2L, "20", true)));
		assertThat(quote.lines()).extracting(QuotedLine::variantId).containsExactly(2L, 1L);
		assertThat(quote.lines().getFirst().quantity()).isEqualTo(6);
		assertThat(quote.subtotal()).isEqualTo("160.00");
	}

	@Test
	void theLimitsAreCheckedAfterMerging() {
		assertThatThrownBy(() -> Pricing.merge(List.of(new Line(1L, 15), new Line(1L, 6))))
			.hasMessage("At most 20 units of one item: 1");
		assertThat(Pricing.merge(List.of(new Line(1L, 15), new Line(1L, 5)))).containsExactly(new Line(1L, 20));
		assertThatThrownBy(() -> Pricing.merge(List.of(new Line(1L, 0)))).hasMessage("Quantity must be at least 1");
		List<Line> many = new ArrayList<>();
		for (long id = 1; id <= 51; id++) {
			many.add(new Line(id, 1));
		}
		assertThatThrownBy(() -> Pricing.merge(many)).hasMessage("A basket can hold at most 50 different items");
		assertThat(Pricing.merge(many.subList(0, 50))).hasSize(50);
		assertThat(Pricing.merge(List.of(new Line(7L, 1), new Line(7L, 1)))).as("duplicates count once").hasSize(1);
	}

	@Test
	void aLineThatCannotBeSoldIsLeftOutOfTheSubtotal() {
		Quote quote = Pricing.quote(List.of(new Line(1L, 2), new Line(2L, 1), new Line(3L, 1)),
				Map.of(1L, priced(1L, "50", false, off(FIXED_AMOUNT, "5")), 2L, priced(2L, "20", true)));
		QuotedLine unavailable = quote.lines().get(0);
		assertThat(unavailable.available()).isFalse();
		assertThat(unavailable.unitPrice()).as("still shown").isEqualTo("45.00");
		assertThat(unavailable.lineTotal()).isNull();
		QuotedLine gone = quote.lines().get(2);
		assertThat(gone.available()).isFalse();
		assertThat(gone.unitPrice()).as("a variant that no longer exists").isNull();
		assertThat(quote.subtotal()).isEqualTo("20.00");
	}

	@Test
	void aCouponTakesAPercentageOfTheSubtotalOrItsValueButNeverMore() {
		assertThat(Pricing.couponAmount(off(PERCENTAGE, "15"), new BigDecimal("333.33"))).isEqualTo("50.00");
		assertThat(Pricing.couponAmount(off(FIXED_AMOUNT, "100"), new BigDecimal("250.00"))).isEqualTo("100.00");
		assertThat(Pricing.couponAmount(off(FIXED_AMOUNT, "300"), new BigDecimal("120.00"))).isEqualTo("120.00");
		assertThat(Pricing.couponAmount(off(PERCENTAGE, "150"), new BigDecimal("80.00"))).isEqualTo("80.00");
	}

	@Test
	void theTotalIsTheSubtotalLessTheCouponNeverBelowZero() {
		assertThat(Pricing.total(new BigDecimal("279.99"), new BigDecimal("50.00"))).isEqualTo("229.99");
		assertThat(Pricing.total(new BigDecimal("20.00"), new BigDecimal("20.00"))).isEqualTo("0.00");
		assertThat(Pricing.total(new BigDecimal("20.00"), new BigDecimal("25.00"))).isEqualTo("0.00");
	}

	@Test
	void anEmptyBasketCostsNothing() {
		assertThat(Pricing.quote(List.of(), Map.of()).subtotal()).isEqualTo("0.00");
	}

	private static Reduction off(DiscountType type, String value) {
		return new Reduction(type, new BigDecimal(value));
	}

	private static Priced priced(long id, String list, boolean available, Reduction... discounts) {
		return new Priced(id, "Blend", "BLEN-0" + id, new BigDecimal(list), available, List.of(discounts));
	}

}
