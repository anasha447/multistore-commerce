package com.ecommerce.store.service.impl.fulfilment;

import com.ecommerce.store.service.interfaces.fulfilment.FulfilmentSkuService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** At start, the Qikink links still in the environment move to the table, once (ADR-0024). */
@Component
@RequiredArgsConstructor
class FulfilmentSkuImport implements ApplicationRunner {

	private final FulfilmentSkuService fulfilmentSkus;

	@Override
	public void run(ApplicationArguments args) {
		fulfilmentSkus.importFromSettings();
	}

}
