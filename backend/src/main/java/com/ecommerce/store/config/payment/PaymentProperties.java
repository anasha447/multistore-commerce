package com.ecommerce.store.config.payment;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The ways to pay this copy offers (PaymentConfig).
 *
 * @param fakeOnline a provider that pays at once: tests and demos only, refused in production
 * @param upi UPI to the store's own UPI ID, confirmed by staff: adventure only (ADR-0021)
 * @param upiHold how long an unpaid UPI order keeps its stock before it is cancelled
 */
@ConfigurationProperties("store.payments")
public record PaymentProperties(@DefaultValue("false") boolean fakeOnline, @DefaultValue("false") boolean upi,
		@DefaultValue("PT24H") Duration upiHold) {
}
