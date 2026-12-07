package com.ecommerce.store.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

import com.ecommerce.store.Api;
import com.ecommerce.store.CapturingMailer;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.TestClock;
import com.ecommerce.store.config.Mailer.Mail;
import com.ecommerce.store.controller.CheckoutTests.Shop;
import com.ecommerce.store.service.interfaces.OrderService;

/** UPI to the adventure store's own UPI ID: the order waits for staff, and is let go when its hold passes (ADR-0021). */
@IntegrationTest
@TestPropertySource(properties = { "store.id=adventure", "store.payments.upi=true", "store.payments.upi-hold=PT24H" })
class UpiPaymentTests {

	private static final String STAFF_ALERT = "alerts@example.com";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private CapturingMailer mails;

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	@Test
	void upiIsOfferedHere() {
		assertThat(api.get("/api/orders/payment-methods", null).text()).isEqualTo("{\"methods\":[\"COD\",\"UPI\",\"ONLINE\"]}");
	}

	@Test
	void aUpiOrderWaitsForStaffWhoConfirmThePayment() {
		String staff = people.manager().accessToken();
		Person buyer = people.customer();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 799.5, 5));
		Shop.add(api, buyer.accessToken(), variant, 2);
		int alerts = mails.to(STAFF_ALERT).size();

		var placed = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("UPI", null), buyer.accessToken()).json();
		long id = placed.get("id").asLong();
		String number = placed.get("orderNumber").asString();
		assertThat(placed.get("status").asString()).isEqualTo("PENDING");
		assertThat(placed.get("paymentStatus").asString()).isEqualTo("PENDING");
		assertThat(placed.get("paymentMethod").asString()).isEqualTo("UPI");
		assertThat(placed.get("total").decimalValue()).isEqualByComparingTo("1599.00");
		assertThat(Shop.stock(api, variant)).as("the stock is held for the buyer").isEqualTo(3);
		Instant hold = jdbc.sql("select hold_expires_at from orders where id = ?").params(id).query(Instant.class).single();
		assertThat(Duration.between(clock.instant(), hold)).isBetween(Duration.ofHours(23).plusMinutes(59), Duration.ofHours(24));

		Mail confirmation = mails.await(buyer.email(), 1).getFirst();
		assertThat(confirmation.text()).contains("Please pay ₹1,599.00 by UPI by ", "keep " + number + " in the note",
				"Pay for your order: http://localhost:3000/orders/" + number);
		Mail toCheck = mails.await(STAFF_ALERT, alerts + 1).getLast();
		assertThat(toCheck.subject()).isEqualTo("UPI payment to check: " + number + ", ₹1,599.00");
		assertThat(toCheck.text()).contains("Open the order: http://localhost:3000/admin/orders/" + number);

		var paid = api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff).json();
		assertThat(paid.get("paymentStatus").asString()).isEqualTo("COMPLETED");
		assertThat(jdbc.sql("select provider || ' ' || status from payment_attempts where order_id = ?").params(id).query(String.class)
			.single()).isEqualTo("UPI COMPLETED");

		clock.advance(Duration.ofHours(25));
		assertThat(orders.letGo(id)).as("a paid order is never let go").isFalse();
		assertThat(orders.pastHold(500)).doesNotContain(id);

		int before = mails.to(STAFF_ALERT).size();
		assertThat(api.post("/api/orders/" + id + "/cancel", null, buyer.accessToken()).json().get("paymentStatus").asString())
			.isEqualTo("REFUNDED");
		Mail cancelled = mails.await(buyer.email(), 2).get(1);
		assertThat(cancelled.text()).contains("You paid ₹1,599.00 online. We will refund it to the way you paid within 5–7 business days.");
		Mail toRefund = mails.await(STAFF_ALERT, before + 1).getLast();
		assertThat(toRefund.subject()).isEqualTo("UPI refund to send: " + number + ", ₹1,599.00");
		assertThat(toRefund.text()).contains("Send the money back from the Google Pay Business app within 5–7 business days");
	}

	@Test
	void anUnpaidUpiOrderIsLetGoWhenItsHoldPasses() {
		String staff = people.manager().accessToken();
		Person buyer = people.customer();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 450, 4));
		Shop.add(api, buyer.accessToken(), variant, 3);
		long id = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("UPI", null), buyer.accessToken()).json().get("id").asLong();
		mails.await(buyer.email(), 1);

		assertThat(orders.letGo(id)).as("not before the hold passes").isFalse();
		assertThat(orders.pastHold(500)).doesNotContain(id);

		clock.advance(Duration.ofHours(24).plusMinutes(1));
		assertThat(orders.pastHold(500)).contains(id);
		assertThat(orders.letGo(id)).isTrue();
		assertThat(orders.letGo(id)).as("twice changes nothing").isFalse();

		var order = api.get("/api/orders/" + id, buyer.accessToken()).json();
		assertThat(order.get("status").asString()).isEqualTo("CANCELLED");
		assertThat(order.get("paymentStatus").asString()).isEqualTo("PENDING");
		assertThat(Shop.stock(api, variant)).as("the stock is back").isEqualTo(4);
		assertThat(jdbc.sql("select note from order_status_history where order_id = ? and to_status = 'CANCELLED'").params(id)
			.query(String.class).single()).isEqualTo("Not paid in time");

		Mail cancelled = mails.await(buyer.email(), 2).get(1);
		assertThat(cancelled.text()).contains("We had not received your UPI payment", "reply to this mail with the UPI transaction ID")
			.doesNotContain("will refund");
	}

	@Test
	void cashOnDeliveryHasNoHoldAndIsNeverLetGo() {
		String staff = people.manager().accessToken();
		Person buyer = people.customer();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 300, 2));
		Shop.add(api, buyer.accessToken(), variant, 1);
		var placed = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer.accessToken()).json();
		long id = placed.get("id").asLong();
		assertThat(jdbc.sql("select hold_expires_at is null from orders where id = ?").params(id).query(Boolean.class).single()).isTrue();

		clock.advance(Duration.ofDays(30));
		assertThat(orders.pastHold(500)).doesNotContain(id);
		assertThat(orders.letGo(id)).isFalse();
		Mail confirmation = mails.await(buyer.email(), 1).getFirst();
		assertThat(confirmation.text()).contains("in cash when it arrives").doesNotContain("UPI");
		assertThat(mails.to(STAFF_ALERT)).noneMatch(mail -> mail.subject().contains(placed.get("orderNumber").asString()));
	}

}
