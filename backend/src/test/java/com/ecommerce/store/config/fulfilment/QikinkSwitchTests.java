package com.ecommerce.store.config.fulfilment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.json.JsonMapper;
import com.ecommerce.store.config.StoreProperties;

/** Qikink exists only in the adventure store, only when switched on, and only with its keys (ADR-0020). */
class QikinkSwitchTests {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(Basics.class, QikinkConfig.class)
		.withPropertyValues("store.qikink.client-id=42", "store.qikink.client-secret=s3cret");

	@Test
	void offByDefaultInEveryStore() {
		runner.withPropertyValues("store.id=adventure").run(context -> assertThat(context).doesNotHaveBean(Qikink.class));
		runner.withPropertyValues("store.id=matessa").run(context -> assertThat(context).doesNotHaveBean(Qikink.class));
	}

	@Test
	void onInAdventure() {
		runner.withPropertyValues("store.id=adventure", "store.qikink.enabled=true")
			.run(context -> assertThat(context).hasSingleBean(Qikink.class));
	}

	@Test
	void refusedInMatessa() {
		runner.withPropertyValues("store.id=matessa", "store.qikink.enabled=true").run(context -> assertThat(context)
			.getFailure().rootCause().hasMessageContaining("Qikink is for the adventure store only"));
	}

	@Test
	void refusedWithoutItsKeys() {
		new ApplicationContextRunner().withUserConfiguration(Basics.class, QikinkConfig.class)
			.withPropertyValues("store.id=adventure", "store.qikink.enabled=true")
			.run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("QIKINK_CLIENT_ID"));
	}

	@Test
	void aBadSkuMapIsRefused() {
		runner.withPropertyValues("store.id=adventure", "store.qikink.enabled=true", "store.qikink.skus=ABC")
			.run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("OUR-SKU=QIKINK-SKU"));
	}

	@EnableConfigurationProperties({ StoreProperties.class, QikinkProperties.class })
	static class Basics {

		@Bean
		JsonMapper jsonMapper() {
			return JsonMapper.builder().build();
		}

		@Bean
		Clock clock() {
			return Clock.systemUTC();
		}

	}

}
