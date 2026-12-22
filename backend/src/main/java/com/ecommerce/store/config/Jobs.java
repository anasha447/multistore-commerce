package com.ecommerce.store.config;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.CompletedEventPublications;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.ecommerce.store.config.cache.StoreCacheManager;

/**
 * What every copy of the app does for itself, again and again. Switches scheduling on, so @Scheduled methods
 * elsewhere (DeniedAccountsJob, CheckoutService.forgetOldKeys,
 * InventoryService.checkLedger) run only where jobs are on.
 */
@Component
@EnableScheduling
@ConditionalOnBooleanProperty(name = "store.jobs", matchIfMissing = true)
@RequiredArgsConstructor
class Jobs {

	private final StoreCacheManager caches;

	private final IncompleteEventPublications incomplete;

	private final CompletedEventPublications completed;

	@Scheduled(fixedDelayString = "PT2S")
	void repeatFailedClears() {
		caches.repeatFailedClears();
	}

	/** Deliveries that failed or were cut off (ARCHITECTURE section 6); listeners tolerate a second run. */
	@Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT5M")
	void retryEvents() {
		incomplete.resubmitIncompletePublicationsOlderThan(Duration.ofMinutes(5));
	}

	@Scheduled(cron = "0 30 3 * * *")
	void forgetDeliveredEvents() {
		completed.deletePublicationsOlderThan(Duration.ofDays(7));
	}

}
