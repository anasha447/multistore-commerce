package com.ecommerce.store.config.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.ResolvableType;
import com.ecommerce.store.config.StoreProperties;
import com.ecommerce.store.model.enums.PaymentMethod;

/** UPI is offered only in the adventure store, and only when switched on (ADR-0021). */
class UpiSwitchTests {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(Basics.class, PaymentConfig.class);

	@Test
	void offByDefault() {
		runner.withPropertyValues("store.id=adventure").run(context -> assertThat(methods(context)).containsExactly(PaymentMethod.COD));
	}

	@Test
	void onInAdventure() {
		runner.withPropertyValues("store.id=adventure", "store.payments.upi=true")
			.run(context -> assertThat(methods(context)).containsExactly(PaymentMethod.COD, PaymentMethod.UPI));
	}

	@Test
	void refusedInMatessa() {
		runner.withPropertyValues("store.id=matessa", "store.payments.upi=true").run(context -> assertThat(context).getFailure()
			.rootCause().hasMessageContaining("UPI is for the adventure store only"));
	}

	@Test
	void aHoldTooShortIsRefused() {
		runner.withPropertyValues("store.id=adventure", "store.payments.upi=true", "store.payments.upi-hold=PT5M")
			.run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("UPI_HOLD"));
	}

	@SuppressWarnings("unchecked")
	private static List<PaymentMethod> methods(org.springframework.context.ApplicationContext context) {
		String name = context.getBeanNamesForType(ResolvableType.forClassWithGenerics(List.class, PaymentProvider.class))[0];
		return ((List<PaymentProvider>) context.getBean(name)).stream().map(PaymentProvider::method).toList();
	}

	@EnableConfigurationProperties({ StoreProperties.class, PaymentProperties.class })
	static class Basics {

	}

}
