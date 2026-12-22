package com.ecommerce.store.config.fulfilment;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;
import com.ecommerce.store.config.StoreProperties;

/**
 * Loaded only when QIKINK_ENABLED is true, and only in the adventure store (ADR-0020). Matessa never has it: with
 * the switch on there, the app does not start.
 */
@Configuration
@ConditionalOnBooleanProperty("store.qikink.enabled")
class QikinkConfig {

	static final String STORE = "adventure";

	@Bean
	Qikink qikink(QikinkProperties settings, StoreProperties store, JsonMapper json, Clock clock) {
		Assert.state(STORE.equals(store.id()), "Qikink is for the adventure store only: set QIKINK_ENABLED=false for " + store.id());
		Assert.hasText(settings.clientId(), "QIKINK_CLIENT_ID must be set when QIKINK_ENABLED is true");
		Assert.hasText(settings.clientSecret(), "QIKINK_CLIENT_SECRET must be set when QIKINK_ENABLED is true");
		Assert.state(settings.baseUrl() != null && settings.baseUrl().startsWith("https://"), "QIKINK_BASE_URL must be https");
		settings.skuMap();
		JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
		requests.setReadTimeout(Duration.ofSeconds(20));
		return new QikinkClient(RestClient.builder().requestFactory(requests), settings, json, clock);
	}

}
