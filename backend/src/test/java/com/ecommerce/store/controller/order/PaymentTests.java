package com.ecommerce.store.controller.order;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.config.payment.PaymentProvider;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.service.interfaces.order.PaymentService;

@IntegrationTest
class PaymentTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private PaymentService payments;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private TransactionTemplate transaction;

	/** Tests switch the fake provider on; production answers { "methods": ["COD"] } and refuses it (ProductionCheck). */
	@Test
	void theMethodsOfThisCopyAreListed() {
		var methods = api.get("/api/orders/payment-methods", null);
		assertShape(methods.json(), "Map<String, List<PaymentMethod>>");
		assertThat(methods.text()).isEqualTo("{\"methods\":[\"COD\",\"ONLINE\"]}");
	}

	@Test
	void cashOnDeliveryWaitsAndIsCompletedWhenPaid() {
		long order = order();
		PaymentProvider.Started started = transaction.execute(status -> payments.start(order, "MA-" + order, PaymentMethod.COD,
				new BigDecimal("450.00")));
		assertThat(started.orderStatus()).isEqualTo(OrderStatus.PENDING);
		assertThat(started.paymentStatus()).isEqualTo(PaymentStatus.PENDING);
		assertThat(started.transactionId()).isNull();
		assertThat(attempt(order)).isEqualTo("COD PENDING 450.00 INR");
		transaction.executeWithoutResult(status -> payments.complete(order));
		assertThat(attempt(order)).isEqualTo("COD COMPLETED 450.00 INR");
		transaction.executeWithoutResult(status -> payments.refund(order));
		assertThat(attempt(order)).isEqualTo("COD REFUNDED 450.00 INR");
	}

	@Test
	void theFakeProviderPaysAtOnce() {
		long order = order();
		PaymentProvider.Started started = transaction.execute(status -> payments.start(order, "MA-" + order, PaymentMethod.ONLINE,
				new BigDecimal("99.00")));
		assertThat(started.orderStatus()).isEqualTo(OrderStatus.PAID);
		assertThat(started.paymentStatus()).isEqualTo(PaymentStatus.COMPLETED);
		assertThat(started.transactionId()).matches("FAKE-[0-9A-F]{16}");
		assertThat(attempt(order)).isEqualTo("FAKE COMPLETED 99.00 INR");
	}

	@Test
	void aMethodThisCopyDoesNotOfferIsRefused() {
		assertThatThrownBy(() -> payments.checkOffered(PaymentMethod.CARD)).hasMessage("Payment method not available: CARD");
		assertThatThrownBy(() -> payments.start(1L, "x", PaymentMethod.COD, BigDecimal.ONE)).as("only inside a transaction")
			.isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
	}

	private String attempt(long order) {
		return jdbc.sql("select provider || ' ' || status || ' ' || amount || ' ' || currency from payment_attempts where order_id = ?")
			.params(order)
			.query(String.class)
			.single();
	}

	private long order() {
		long id = BaseEntity.newId();
		jdbc.sql("""
				insert into orders (id, order_number, user_id, status, subtotal, discount_amount, total, shipping_address_snapshot,
				  payment_status, payment_method, shipping_status, created_at, updated_at)
				values (?, ?, ?, 'PENDING', 10, 0, 10, '{}'::jsonb, 'PENDING', 'COD', 'PENDING', now(), now())""")
			.params(id, "T-" + UUID.randomUUID().toString().substring(0, 12), people.customer().id())
			.update();
		return id;
	}

}
