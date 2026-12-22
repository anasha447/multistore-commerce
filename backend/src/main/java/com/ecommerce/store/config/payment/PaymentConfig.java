package com.ecommerce.store.config.payment;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.security.SecureRandom;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;
import com.ecommerce.store.config.StoreProperties;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;

/**
 * The ways to pay this copy offers. UPI only in the adventure store (ADR-0021); the fake online provider only when
 * asked, and never in production.
 */
@Configuration
class PaymentConfig {

	static final String UPI_STORE = "adventure";

	@Bean
	List<PaymentProvider> paymentProviders(PaymentProperties settings, StoreProperties store) {
		List<PaymentProvider> providers = new ArrayList<>(List.of(new CashOnDelivery()));
		if (settings.upi()) {
			// Matessa's frozen storefront cannot show a QR code: an order there could never be paid
			Assert.state(UPI_STORE.equals(store.id()), "UPI is for the adventure store only: set UPI_PAYMENTS=false for " + store.id());
			Assert.state(settings.upiHold().compareTo(Duration.ofMinutes(30)) >= 0, "UPI_HOLD must be at least 30 minutes");
			providers.add(new Upi(settings.upiHold()));
		}
		if (settings.fakeOnline()) {
			providers.add(new FakeOnline());
		}
		return List.copyOf(providers);
	}

	/** The order waits for the cash: PENDING until staff mark it paid. */
	static final class CashOnDelivery implements PaymentProvider {

		@Override
		public PaymentMethod method() {
			return PaymentMethod.COD;
		}

		@Override
		public String name() {
			return "COD";
		}

		@Override
		public Started start(String orderNumber, BigDecimal amount) {
			return new Started(OrderStatus.PENDING, PaymentStatus.PENDING, orderNumber, null, null);
		}

	}

	/**
	 * Paid to the store's UPI ID from a QR code or a UPI link the storefront shows; nothing tells us it arrived, so the
	 * order waits for staff, and is let go when its hold passes.
	 */
	record Upi(Duration hold) implements PaymentProvider {

		@Override
		public PaymentMethod method() {
			return PaymentMethod.UPI;
		}

		@Override
		public String name() {
			return "UPI";
		}

		@Override
		public Started start(String orderNumber, BigDecimal amount) {
			return new Started(OrderStatus.PENDING, PaymentStatus.PENDING, orderNumber, null, hold);
		}

	}

	/** For tests and demos: paid at once, with a made-up transaction id. */
	static final class FakeOnline implements PaymentProvider {

		private static final SecureRandom RANDOM = new SecureRandom();

		@Override
		public PaymentMethod method() {
			return PaymentMethod.ONLINE;
		}

		@Override
		public String name() {
			return "FAKE";
		}

		@Override
		public Started start(String orderNumber, BigDecimal amount) {
			byte[] id = new byte[8];
			RANDOM.nextBytes(id);
			String transaction = "FAKE-" + HexFormat.of().formatHex(id).toUpperCase();
			return new Started(OrderStatus.PAID, PaymentStatus.COMPLETED, transaction, transaction, null);
		}

	}

}
