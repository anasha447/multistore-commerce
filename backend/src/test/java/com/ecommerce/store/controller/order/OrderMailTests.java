package com.ecommerce.store.controller.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.IncompleteEventPublications;

import com.ecommerce.store.Api;
import com.ecommerce.store.CapturingMailer;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.config.mail.Mailer.Mail;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;
import com.ecommerce.store.service.event.OrderPlaced;
import com.ecommerce.store.service.interfaces.notification.NotificationService;

/** Order mails go out after commit, from stored events, once each. */
@IntegrationTest
class OrderMailTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private CapturingMailer mails;

	@Autowired
	private IncompleteEventPublications incomplete;

	@Autowired
	private NotificationService notifications;

	@Test
	void anAccountHearsWhenItsOrderIsPlacedShippedAndDelivered() {
		String staff = people.manager().accessToken();
		Person buyer = people.customer();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 123456, 5));
		Shop.add(api, buyer.accessToken(), variant, 2);
		var placed = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer.accessToken()).json();
		long id = placed.get("id").asLong();
		String number = placed.get("orderNumber").asString();

		Mail confirmation = mails.await(buyer.email(), 1).getFirst();
		assertThat(confirmation.subject()).isEqualTo("Your Matessa order " + number);
		assertThat(confirmation.text()).contains("₹2,46,912", "You pay ₹2,46,912 in cash when it arrives.",
				"http://localhost:3000/orders/" + number);
		assertThat(confirmation.html()).contains("#2F3B28", "href=\"http://localhost:3000/orders/" + number + "\"").doesNotContain("cid:logo");

		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		api.put("/api/orders/" + id + "/shipping", Map.of("shippingMethod", "Express", "trackingNumber", "TRK-42"), staff);
		api.put("/api/orders/" + id + "/status", Map.of("status", "SHIPPED"), staff);
		api.put("/api/orders/" + id + "/status", Map.of("status", "DELIVERED"), staff);

		List<Mail> all = mails.await(buyer.email(), 3);
		assertThat(all).extracting(Mail::subject).containsExactly("Your Matessa order " + number,
				"Your order " + number + " is on its way", "Your order " + number + " has been delivered");
		assertThat(all.get(1).text()).contains("Shipping: Express.", "Tracking number: TRK-42.");
		for (Mail mail : all) {
			assertThat(mail.text() + mail.html()).as("no secrets").doesNotContain(buyer.password(), buyer.accessToken(),
					buyer.refreshToken());
		}
	}

	@Test
	void aGuestGetsTheTrackLinkWithTheNumberOnly() {
		String staff = people.manager().accessToken();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 499, 5));
		String email = People.email();
		var placed = api.post(GuestCheckoutTests.GUEST,
				GuestCheckoutTests.guest(email, List.of(GuestCheckoutTests.line(variant, 1)), null), null).json();
		String number = placed.get("orderNumber").asString();

		Mail mail = mails.await(email, 1).getFirst();
		assertThat(mail.text()).contains("Track your order: http://localhost:3000/track?number=" + number);
		assertThat(mail.text() + mail.html()).as("the address is never in the mail").doesNotContainIgnoringCase(email);
	}

	@Test
	void aCancelledPaidOrderSaysItWillBeRefunded() {
		String staff = people.manager().accessToken();
		Person buyer = people.customer();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 800, 5));
		Shop.add(api, buyer.accessToken(), variant, 1);
		long id = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("ONLINE", null), buyer.accessToken()).json().get("id").asLong();
		mails.await(buyer.email(), 1);
		api.post("/api/orders/" + id + "/cancel", null, buyer.accessToken());

		Mail cancelled = mails.await(buyer.email(), 2).get(1);
		assertThat(cancelled.subject()).endsWith("has been cancelled");
		assertThat(cancelled.text()).contains("You paid ₹800.00 online. We will refund it to the way you paid within 5–7 business days.");
	}

	@Test
	void aFailedMailIsTriedAgainAndADeliveryTwiceSendsOne() {
		String staff = people.manager().accessToken();
		Person buyer = people.customer();
		mails.fail(buyer.email(), 1);
		long variant = Shop.variantOf(api, Shop.product(api, staff, 100, 5));
		Shop.add(api, buyer.accessToken(), variant, 1);
		long id = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer.accessToken()).json().get("id").asLong();
		String key = "order-placed:" + id;
		waitFor(key, "FAILED");
		assertThat(mails.to(buyer.email())).isEmpty();

		incomplete.resubmitIncompletePublications(publication -> publication.getEvent() instanceof OrderPlaced placed && placed.orderId() == id);
		assertThat(mails.await(buyer.email(), 1)).hasSize(1);
		waitFor(key, "SENT");

		notifications.orderPlaced(new OrderPlaced(id));
		incomplete.resubmitIncompletePublications(publication -> publication.getEvent() instanceof OrderPlaced placed && placed.orderId() == id);
		assertThat(mails.await(buyer.email(), 2)).as("one mail, however often it is delivered").hasSize(1);
		assertThat(jdbc.sql("select count(*) from sent_mail where dedupe_key = ? and error is null").params(key).query(Integer.class).single())
			.isEqualTo(1);
	}

	private void waitFor(String key, String status) {
		Instant until = Instant.now().plus(Duration.ofSeconds(5));
		while (Instant.now().isBefore(until)) {
			List<String> found = jdbc.sql("select status from sent_mail where dedupe_key = ?").params(key).query(String.class).list();
			if (found.contains(status)) {
				return;
			}
			try {
				Thread.sleep(25);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(ex);
			}
		}
		throw new AssertionError(key + " never became " + status);
	}

}
