package com.ecommerce.store.service.impl.order;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.ecommerce.store.service.interfaces.order.OrderService;

/**
 * Lets go of UPI orders nobody paid in time (ADR-0021): each in its own transaction, so one that fails leaves the
 * rest alone. Cash on delivery has no hold and is never touched.
 */
@Slf4j
@Component
@EnableScheduling
@ConditionalOnBooleanProperty(name = "store.jobs", matchIfMissing = true)
@RequiredArgsConstructor
class UnpaidOrdersJob {

	private static final int RUN = 50;

	private final OrderService orders;

	private final MeterRegistry meters;

	@Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT2M")
	void letGoOfUnpaidOrders() {
		for (Long id : orders.pastHold(RUN)) {
			try {
				if (orders.letGo(id)) {
					meters.counter("store.orders.unpaid.cancelled").increment();
					log.info("Order {} cancelled: not paid before its hold passed", id);
				}
			}
			catch (ObjectOptimisticLockingFailureException ex) {
				// staff or another copy changed it a moment ago; the next run looks again
				log.info("Order {} changed while being let go; tried again next run", id);
			}
			catch (RuntimeException ex) {
				meters.counter("store.orders.unpaid.failed").increment();
				log.warn("Order {} could not be let go", id, ex);
			}
		}
	}

}
