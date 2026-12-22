package com.ecommerce.store.service.support;

import static com.ecommerce.store.model.enums.OrderStatus.CANCELLED;
import static com.ecommerce.store.model.enums.OrderStatus.DELIVERED;
import static com.ecommerce.store.model.enums.OrderStatus.PAID;
import static com.ecommerce.store.model.enums.OrderStatus.PENDING;
import static com.ecommerce.store.model.enums.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.ecommerce.store.model.enums.OrderStatus;

/** The state machine and order numbers, without Spring. */
class OrderRulesTests {

	private static final Map<OrderStatus, Set<OrderStatus>> LEGAL = Map.of(PENDING, EnumSet.of(PAID, CANCELLED), PAID,
			EnumSet.of(SHIPPED, CANCELLED), SHIPPED, EnumSet.of(DELIVERED), DELIVERED, EnumSet.noneOf(OrderStatus.class), CANCELLED,
			EnumSet.noneOf(OrderStatus.class));

	@Test
	void onlyTheDocumentedMovesAreLegal() {
		for (OrderStatus from : OrderStatus.values()) {
			for (OrderStatus to : OrderStatus.values()) {
				assertThat(from.canMoveTo(to)).as(from + " to " + to).isEqualTo(LEGAL.get(from).contains(to));
			}
		}
	}

	@Test
	void anOrderNumberIsTheStoreTheShopsDayAndSixRandomCharacters() {
		// 29 November 2026, 20:00 UTC is already 30 November in India
		Instant evening = Instant.parse("2026-11-29T20:00:00Z");
		assertThat(OrderNumbers.next("matessa", evening)).matches("MA261130-[0-9A-HJKMNP-TV-Z]{6}");
		assertThat(OrderNumbers.next("adventure", Instant.parse("2026-11-29T10:00:00Z"))).startsWith("AD261129-");
	}

	@Test
	void numbersUseCrockfordCharactersOnlyAndRarelyRepeat() {
		assertThat(OrderNumbers.ALPHABET).hasSize(32).doesNotContain("I", "L", "O", "U");
		SplittableRandom random = new SplittableRandom(7);
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < 10_000; i++) {
			seen.add(OrderNumbers.next("matessa", Instant.EPOCH, random));
		}
		assertThat(seen).hasSizeGreaterThan(9_990);
	}

}
