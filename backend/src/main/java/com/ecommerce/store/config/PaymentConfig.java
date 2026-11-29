package com.ecommerce.store.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.security.SecureRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;

/** The ways to pay this copy offers. The fake online provider only when asked, and never in production. */
@Configuration
class PaymentConfig {

	@Bean
	List<PaymentProvider> paymentProviders(@Value("${store.payments.fake-online:false}") boolean fakeOnline) {
		List<PaymentProvider> providers = new ArrayList<>(List.of(new CashOnDelivery()));
		if (fakeOnline) {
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
			return new Started(OrderStatus.PENDING, PaymentStatus.PENDING, orderNumber, null);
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
			return new Started(OrderStatus.PAID, PaymentStatus.COMPLETED, transaction, transaction);
		}

	}

}
