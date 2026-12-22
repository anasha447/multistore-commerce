package com.ecommerce.store.controller.order;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;

@IntegrationTest
public class CheckoutTests {

	public static final String ORDERS = "/api/orders";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void theCartBecomesAnOrderWithItsDiscountCouponStockAndHistory() {
		String staff = people.manager().accessToken();
		long tea = Shop.product(api, staff, 200, 10);
		long cup = Shop.product(api, staff, 50, 10);
		api.post("/api/discounts", Map.of("productId", tea, "type", "PERCENTAGE", "value", 10, "validFrom", "2026-01-01T00:00:00Z",
				"validTo", "2099-01-01T00:00:00Z"), staff);
		String code = Shop.coupon(api, staff, "FIXED_AMOUNT", 30);
		Person shopper = people.customer();
		String token = shopper.accessToken();
		long teaVariant = Shop.variantOf(api, tea);
		long cupVariant = Shop.variantOf(api, cup);
		Shop.add(api, token, teaVariant, 2);
		Shop.add(api, token, cupVariant, 1);

		Answer placed = api.post(ORDERS, checkout("COD", code), token);
		assertThat(placed.status()).isEqualTo(201);
		JsonNode order = placed.json();
		assertShape(order, "OrderResponse");
		assertThat(order.get("orderNumber").asString()).matches("MA\\d{6}-[0-9A-HJKMNP-TV-Z]{6}");
		assertThat(order.get("userId").asLong()).isEqualTo(shopper.id());
		assertThat(order.get("status").asString()).isEqualTo("PENDING");
		assertThat(order.get("paymentStatus").asString()).isEqualTo("PENDING");
		assertThat(order.get("shippingStatus").asString()).isEqualTo("PENDING");
		assertThat(order.get("subtotal").decimalValue()).isEqualByComparingTo("410");
		assertThat(order.get("discountAmount").decimalValue()).isEqualByComparingTo("30");
		assertThat(order.get("total").decimalValue()).isEqualByComparingTo("380");
		assertThat(order.get("couponCode").asString()).isEqualTo(code);
		assertThat(order.get("shippingMethod").asString()).isEqualTo("Standard");
		JsonNode address = JsonMapper.builder().build().readTree(order.get("shippingAddress").asString());
		assertThat(address.get("city").asString()).as("a string holding JSON").isEqualTo("Bengaluru");
		JsonNode first = order.get("items").get(0);
		assertThat(first.get("productVariantId").asLong()).isEqualTo(teaVariant);
		assertThat(first.get("unitPrice").decimalValue()).isEqualByComparingTo("180");
		assertThat(first.get("lineTotal").decimalValue()).isEqualByComparingTo("360");
		assertThat(first.get("productName").asString()).isEqualTo("Cardamom mate");

		long orderId = order.get("id").asLong();
		assertThat(Shop.stock(api, teaVariant)).isEqualTo(8);
		assertThat(Shop.stock(api, cupVariant)).isEqualTo(9);
		assertThat(api.get("/api/cart", token).json().get("items")).as("cart emptied").isEmpty();
		assertThat(jdbc.sql("select used_count from coupons where code = ?").params(code).query(Integer.class).single()).isEqualTo(1);
		assertThat(jdbc.sql("select to_status from order_status_history where order_id = ? and from_status is null").params(orderId)
			.query(String.class).single()).isEqualTo("PENDING");
		assertThat(jdbc.sql("select count(*) from stock_movements where reference = ?").params(order.get("orderNumber").asString())
			.query(Integer.class).single()).isEqualTo(2);
		assertThat(jdbc.sql("select provider from payment_attempts where order_id = ?").params(orderId).query(String.class).single())
			.isEqualTo("COD");
	}

	@Test
	void aFakeOnlinePaymentIsPaidAtOnce() {
		String token = people.customer().accessToken();
		Shop.add(api, token, Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 99, 3)), 1);
		JsonNode order = api.post(ORDERS, checkout("ONLINE", null), token).json();
		assertThat(order.get("status").asString()).isEqualTo("PAID");
		assertThat(order.get("paymentStatus").asString()).isEqualTo("COMPLETED");
		assertThat(order.get("transactionId").asString()).startsWith("FAKE-");
	}

	@Test
	void anEmptyCartOrAMethodNotOfferedIsABadRequest() {
		String token = people.customer().accessToken();
		Answer empty = api.post(ORDERS, checkout("COD", null), token);
		assertThat(empty.status()).isEqualTo(400);
		assertThat(empty.message()).isEqualTo("Cart is empty");
		Shop.add(api, token, Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 10, 3)), 1);
		assertThat(api.post(ORDERS, checkout("CARD", null), token).message()).isEqualTo("Payment method not available: CARD");
		assertThat(api.post(ORDERS, checkout("COD", null), null).status()).isEqualTo(401);
	}

	@Test
	void aRefusedCheckoutLeavesNothingBehind() {
		String staff = people.manager().accessToken();
		long plenty = Shop.variantOf(api, Shop.product(api, staff, 20, 10));
		long scarce = Shop.variantOf(api, Shop.product(api, staff, 30, 1));
		String code = Shop.coupon(api, staff, "PERCENTAGE", 10);
		String token = people.customer().accessToken();
		Shop.add(api, token, plenty, 3);
		Shop.add(api, token, scarce, 2);
		int orders = count("orders");

		Answer refused = api.post(ORDERS, checkout("COD", code), token);
		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.message()).isEqualTo("Not enough stock.");
		assertThat(Shop.stock(api, plenty)).as("taken, then rolled back").isEqualTo(10);
		assertThat(Shop.stock(api, scarce)).isEqualTo(1);
		assertThat(api.get("/api/cart", token).json().get("items")).hasSize(2);
		assertThat(jdbc.sql("select used_count from coupons where code = ?").params(code).query(Integer.class).single()).isZero();
		assertThat(count("orders")).isEqualTo(orders);

		String other = people.customer().accessToken();
		Shop.add(api, other, plenty, 1);
		Answer badCoupon = api.post(ORDERS, checkout("COD", "NO-SUCH-" + code), other);
		assertThat(badCoupon.status()).isEqualTo(409);
		assertThat(badCoupon.message()).isEqualTo("Coupon not applicable: Coupon not found");
	}

	@Test
	void aLineThatCannotBeSoldIsAConflict() {
		String staff = people.manager().accessToken();
		long product = Shop.product(api, staff, 15, 5);
		long variant = Shop.variantOf(api, product);
		String token = people.customer().accessToken();
		Shop.add(api, token, variant, 1);
		api.delete("/api/products/" + product, staff);
		Answer refused = api.post(ORDERS, checkout("COD", null), token);
		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.message()).isEqualTo("Variant is not available: " + variant);
	}

	private int count(String table) {
		return jdbc.sql("select count(*) from " + table).query(Integer.class).single();
	}

	public static Map<String, Object> checkout(String method, String coupon) {
		Map<String, Object> body = new HashMap<>(Map.of("shippingAddress", address(), "paymentMethod", method, "shippingMethod", "Standard"));
		if (coupon != null) {
			body.put("couponCode", coupon);
		}
		return body;
	}

	public static Map<String, Object> address() {
		return Map.of("recipientName", "Mira Das", "line1", "12 MG Road", "city", "Bengaluru", "state", "Karnataka", "postalCode",
				"560001", "country", "India", "phone", "9876543210");
	}

	/** Small helpers to set up a shop through the API. */
	public static final class Shop {

		public static long product(Api api, String staff, Number price, int stock) {
			long category = api.post("/api/categories", Map.of("name", "Blends", "slug", "c-" + UUID.randomUUID(), "displayOrder", 0), staff)
				.json().get("id").asLong();
			return api.post("/api/products", Map.of("categoryId", category, "name", "Cardamom mate", "slug", "p-" + UUID.randomUUID(),
					"basePrice", price, "stockQuantity", stock), staff).json().get("id").asLong();
		}

		public static long variantOf(Api api, long product) {
			return api.get("/api/products/" + product + "/variants", null).json().get(0).get("id").asLong();
		}

		public static int stock(Api api, long variant) {
			return api.get("/api/variants/" + variant, null).json().get("stockQuantity").asInt();
		}

		public static void add(Api api, String token, long variant, int quantity) {
			assertThat(api.post("/api/cart/items", Map.of("productVariantId", variant, "quantity", quantity), token).status()).isEqualTo(201);
		}

		public static String coupon(Api api, String staff, String type, Number value) {
			String code = "C" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
			api.post("/api/coupons", Map.of("code", code, "discountType", type, "discountValue", value, "validFrom", "2026-01-01T00:00:00Z",
					"validUntil", "2099-01-01T00:00:00Z"), staff);
			return code;
		}

	}

}
