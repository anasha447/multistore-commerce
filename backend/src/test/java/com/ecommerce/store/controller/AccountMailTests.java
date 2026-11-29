package com.ecommerce.store.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.ecommerce.store.Api;
import com.ecommerce.store.CapturingMailer;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.config.Mailer.Mail;
import com.ecommerce.store.controller.CheckoutTests.Shop;

/** The welcome code, the new manager's notice and the low-stock alert. */
@IntegrationTest
class AccountMailTests {

	private static final String ALERTS = "alerts@example.com";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private CapturingMailer mails;

	@Test
	void aFirstSignUpIsMailedItsCodeAndARepeatIsNot() {
		String email = People.email();
		String code = api.post("/api/subscribers", Map.of("email", email), null).json().get("couponCode").asString();
		api.post("/api/subscribers", Map.of("email", email), null);

		List<Mail> sent = mails.await(email, 2);
		assertThat(sent).hasSize(1);
		assertThat(sent.getFirst().subject()).isEqualTo("Welcome to Matessa: 15% off your first order");
		assertThat(sent.getFirst().text()).contains("Your code  " + code, "http://localhost:3000/shop");
		assertThat(sent.getFirst().html()).contains(code, "#2F3B28", "#EADBA2", "#3E5F2D");
	}

	@Test
	void aNewManagerHearsWithoutThePassword() {
		String email = People.email();
		String password = People.password();
		api.post("/api/admin/users", Map.of("email", email, "password", password, "firstName", "Dev", "lastName", "Nair"),
				people.admin().accessToken());

		Mail notice = mails.await(email, 1).getFirst();
		assertThat(notice.subject()).isEqualTo("Your Matessa staff account");
		assertThat(notice.text()).startsWith("Hello Dev").contains("http://localhost:3000/login");
		assertThat(notice.text() + notice.html()).doesNotContain(password);
	}

	@Test
	void lowStockIsMailedOncePerVariantPerDay() {
		String staff = people.manager().accessToken();
		long product = Shop.product(api, staff, 50, 1);
		var variant = api.post("/api/products/" + product + "/variants", Map.of("size", "L", "stockQuantity", 4, "restockLevel", 2), staff)
			.json();
		long id = variant.get("id").asLong();
		String sku = variant.get("sku").asString();
		Person buyer = people.customer();
		Shop.add(api, buyer.accessToken(), id, 1);
		api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer.accessToken());
		assertThat(alerts(sku)).as("3 left is above the level").isEmpty();

		for (int i = 0; i < 2; i++) {
			Shop.add(api, buyer.accessToken(), id, 1);
			api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer.accessToken());
		}
		mails.await(buyer.email(), 3);
		mails.await(ALERTS, Integer.MAX_VALUE);
		List<Mail> alerts = alerts(sku);
		assertThat(alerts).hasSize(1);
		// the level is read when the mail goes out, so a sale in between may show
		assertThat(alerts.getFirst().text()).containsPattern("\\(" + sku + "\\) is down to [12]\\. Its restock level is 2\\.");
	}

	private List<Mail> alerts(String sku) {
		return mails.to(ALERTS).stream().filter(mail -> mail.subject().equals("Low stock: " + sku)).toList();
	}

}
