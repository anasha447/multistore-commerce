package com.ecommerce.store.config.cache;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.ecommerce.store.repository.promotion.DiscountRepository;

/** How long a cached price may live: until the next discount starts or ends (CACHING.md, discounts and time). */
@Component
@RequiredArgsConstructor
class PriceHorizon {

	private final DiscountRepository discounts;

	private final Clock clock;

	/** Empty when no active discount will start or end. */
	Optional<Duration> left() {
		Instant now = clock.instant();
		return Optional.ofNullable(discounts.findNextChange(now)).map(next -> Duration.between(now, next));
	}

}
