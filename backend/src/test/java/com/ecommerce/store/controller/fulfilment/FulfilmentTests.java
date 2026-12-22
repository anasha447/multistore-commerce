package com.ecommerce.store.controller.fulfilment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ecommerce.store.Api;
import com.ecommerce.store.FakeQikink;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;
import com.ecommerce.store.config.fulfilment.Qikink;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;
import com.ecommerce.store.controller.order.CheckoutTests;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.service.event.OrderStatusChanged;
import com.ecommerce.store.service.interfaces.fulfilment.FulfilmentService;
import com.ecommerce.store.service.interfaces.fulfilment.FulfilmentSkuService;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

/** Adventure hands Qikink's pieces to Qikink at PAID and follows them to the door (ADR-0020). */
@IntegrationTest
@Import(FakeQikink.Configuration.class)
@TestPropertySource(properties = { "store.id=adventure", "store.qikink.enabled=true", "store.qikink.client-id=test",
		"store.qikink.client-secret=test",
		"store.qikink.skus=QKT-IMPORT=plain:MRnHs-Bk-L,QKT-NOBODY=QK-NONE" })
class FulfilmentTests {

	private static final AtomicInteger SKU = new AtomicInteger();

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private FakeQikink qikink;

	@Autowired
	private FulfilmentService fulfilments;

	@Autowired
	private FulfilmentSkuService fulfilmentSkus;

	@Test
	void cashOnDeliveryGoesAtMarkDispatchedAndIsFollowedToTheDoor() {
		String staff = people.manager().accessToken();
		String sku = qikinkSku();
		long variant = variant(staff, 799, sku);
		var placed = order(variant, 2);
		long id = placed.get("id").asLong();
		String number = placed.get("orderNumber").asString();
		String reference = number.replace('-', '_');

		pause();
		assertThat(qikink.order(reference)).as("nothing goes before staff mark it").isEmpty();

		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		Qikink.NewOrder sent = await(() -> qikink.order(reference));
		assertThat(sent.cashOnDelivery()).isTrue();
		assertThat(sent.total()).isEqualByComparingTo("1598");
		assertThat(sent.lines()).singleElement().satisfies(line -> {
			assertThat(line.sku()).isEqualTo("QK-TEE-" + sku.substring(4));
			assertThat(line.quantity()).isEqualTo(2);
			assertThat(line.unitPrice()).isEqualByComparingTo(new BigDecimal("799"));
		});
		assertThat(sent.address()).isEqualTo(new Qikink.Address("Mira", "Das", "12 MG Road", null, "9876543210",
				sent.address().email(), "Bengaluru", "560001", "Karnataka", "IN"));
		assertThat(sent.address().email()).contains("@");
		awaitStatus(id, "SENT");

		long external = qikink.id(reference).orElseThrow();
		qikink.say(external, "Printed", null, null);
		fulfilments.followUp();
		assertThat(api.get("/api/orders/" + id, staff).json().get("status").asString()).isEqualTo("PAID");

		qikink.say(external, "In-Transit", "Delhivery", "AWB4242");
		fulfilments.followUp();
		var shipped = api.get("/api/orders/" + id, staff).json();
		assertThat(shipped.get("status").asString()).isEqualTo("SHIPPED");
		assertThat(shipped.get("trackingNumber").asString()).isEqualTo("AWB4242");
		assertThat(shipped.get("shippingMethod").asString()).isEqualTo("Qikink, Delhivery");

		qikink.say(external, "Delivered", "Delhivery", "AWB4242");
		fulfilments.followUp();
		assertThat(api.get("/api/orders/" + id, staff).json().get("status").asString()).isEqualTo("DELIVERED");
		assertThat(status(id)).isEqualTo("DONE");
	}

	@Test
	void anOrderWithoutQikinkPiecesIsLeftAlone() {
		String staff = people.manager().accessToken();
		long variant = Shop.variantOf(api, Shop.product(api, staff, 450, 5));
		long id = order(variant, 1).get("id").asLong();
		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		pause();
		assertThat(row(id)).isEmpty();
	}

	@Test
	void aMixedOrderIsHeldForStaff() {
		String staff = people.manager().accessToken();
		long ours = variant(staff, 799, qikinkSku());
		long other = Shop.variantOf(api, Shop.product(api, staff, 450, 5));
		String buyer = people.customer().accessToken();
		Shop.add(api, buyer, ours, 1);
		Shop.add(api, buyer, other, 1);
		long id = api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer).json().get("id").asLong();
		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		awaitStatus(id, "HELD");
		assertThat(error(id)).startsWith("Mixed order");
	}

	@Test
	void aRefusalIsHeldWithQikinksWords() {
		String staff = people.manager().accessToken();
		long id = order(variant(staff, 799, qikinkSku()), 1).get("id").asLong();
		qikink.failNext(new Qikink.Rejected("Invalid value for sku"));
		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		awaitStatus(id, "HELD");
		assertThat(error(id)).isEqualTo("Qikink refused it: Invalid value for sku");
	}

	@Test
	void aFailureOnTheWayIsTriedAgainAndSentOnce() {
		String staff = people.manager().accessToken();
		var placed = order(variant(staff, 799, qikinkSku()), 1);
		long id = placed.get("id").asLong();
		qikink.failNext(new Qikink.Unavailable("Qikink answered 503"));
		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		awaitStatus(id, "FAILED");

		fulfilments.orderStatusChanged(new OrderStatusChanged(id, OrderStatus.PAID));
		awaitStatus(id, "SENT");
		fulfilments.orderStatusChanged(new OrderStatusChanged(id, OrderStatus.PAID));
		pause();
		assertThat(status(id)).isEqualTo("SENT");
		assertThat(qikink.id(placed.get("orderNumber").asString().replace('-', '_'))).isPresent();
	}

	@Test
	void cancellingAnOrderQikinkHasHoldsItForStaff() {
		String staff = people.manager().accessToken();
		long id = order(variant(staff, 799, qikinkSku()), 1).get("id").asLong();
		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		awaitStatus(id, "SENT");
		api.put("/api/orders/" + id + "/status", Map.of("status", "CANCELLED"), staff);
		awaitStatus(id, "HELD");
		assertThat(error(id)).contains("cancel it in the Qikink dashboard");
	}

	@Test
	void theEnvListIsCopiedOnceWhileNoLinkExists() {
		String staff = people.manager().accessToken();
		jdbc.sql("delete from fulfilment_skus").update();
		long imported = Shop.variantOf(api, Shop.product(api, staff, 500, 3));
		jdbc.sql("update product_variants set sku = 'QKT-OLD-' || id where sku = 'QKT-IMPORT'").update();
		jdbc.sql("update product_variants set sku = 'QKT-IMPORT' where id = :id").param("id", imported).update();

		fulfilmentSkus.importFromSettings();
		assertThat(linkOf(imported)).contains("MRnHs-Bk-L plain");

		long other = Shop.variantOf(api, Shop.product(api, staff, 500, 3));
		link(other, "QK-OTHER");
		jdbc.sql("delete from fulfilment_skus where variant_id = :id").param("id", imported).update();
		fulfilmentSkus.importFromSettings();
		assertThat(linkOf(imported)).as("a link removed in the console stays removed").isEmpty();
	}

	@Test
	void anUnlinkedVariantIsShippedByUs() {
		String staff = people.manager().accessToken();
		long variant = variant(staff, 650, qikinkSku());
		jdbc.sql("delete from fulfilment_skus where variant_id = :id").param("id", variant).update();
		long id = order(variant, 1).get("id").asLong();
		api.put("/api/orders/" + id + "/status", Map.of("status", "PAID"), staff);
		pause();
		assertThat(row(id)).isEmpty();
	}

	private static String qikinkSku() {
		return "QKT-" + SKU.incrementAndGet();
	}

	/** A variant Qikink makes, linked to Qikink's SKU QK-TEE-n. */
	private long variant(String staff, int price, String sku) {
		long variant = Shop.variantOf(api, Shop.product(api, staff, price, 10));
		link(variant, "QK-TEE-" + sku.substring(4));
		return variant;
	}

	private void link(long variant, String qikinkSku) {
		jdbc.sql("insert into fulfilment_skus (variant_id, provider, external_sku, created_at, updated_at) values (:id, 'QIKINK', :sku, now(), now())")
			.param("id", variant).param("sku", qikinkSku).update();
	}

	private Optional<String> linkOf(long variant) {
		return jdbc.sql("select external_sku || case when plain then ' plain' else '' end from fulfilment_skus where variant_id = :id")
			.param("id", variant).query(String.class).optional();
	}

	private tools.jackson.databind.JsonNode order(long variant, int quantity) {
		String buyer = people.customer().accessToken();
		Shop.add(api, buyer, variant, quantity);
		return api.post(CheckoutTests.ORDERS, CheckoutTests.checkout("COD", null), buyer).json();
	}

	private Optional<String> row(long orderId) {
		return jdbc.sql("select status from fulfilments where order_id = :id").param("id", orderId).query(String.class).optional();
	}

	private String status(long orderId) {
		return row(orderId).orElse(null);
	}

	private String error(long orderId) {
		return jdbc.sql("select error from fulfilments where order_id = :id").param("id", orderId).query(String.class).single();
	}

	private void awaitStatus(long orderId, String wanted) {
		await(() -> row(orderId).filter(wanted::equals));
	}

	private static <T> T await(Supplier<Optional<T>> what) {
		Instant end = Instant.now().plus(Duration.ofSeconds(10));
		while (Instant.now().isBefore(end)) {
			Optional<T> found = what.get();
			if (found.isPresent()) {
				return found.get();
			}
			pause(50);
		}
		throw new AssertionError("Not there after 10 seconds");
	}

	private static void pause() {
		pause(500);
	}

	private static void pause(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

}
