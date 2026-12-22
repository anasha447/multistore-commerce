package com.ecommerce.store.config.fulfilment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** The calls as Qikink documents them, against a recorded server: no network. */
class QikinkClientTests {

	private static final String BASE = "https://sandbox.qikink.com";

	private static final String TOKEN = "{\"ClientId\":\"42\",\"Accesstoken\":\"tok-1\",\"expires_in\":3600}";

	private MockRestServiceServer server;

	private QikinkClient qikink;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		qikink = new QikinkClient(builder, new QikinkProperties(true, BASE, "42", "s3cret", null), JsonMapper.builder().build(),
				Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC));
	}

	@Test
	void anOrderIsCreatedWithATokenThatIsKept() {
		server.expect(requestTo(BASE + "/api/token")).andExpect(method(HttpMethod.POST))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
			.andExpect(content().string("ClientId=42&client_secret=s3cret"))
			.andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order/create")).andExpect(method(HttpMethod.POST))
			.andExpect(header("ClientId", "42")).andExpect(header("Accesstoken", "tok-1"))
			.andExpect(content().json("""
					{"order_number":"AD261206_39G97H","qikink_shipping":"1","gateway":"COD","total_order_value":"1598.00",
					 "line_items":[{"search_from_my_products":1,"quantity":"2","sku":"QK-TEE","price":"799.00"}],
					 "shipping_address":{"first_name":"Mira","last_name":"Das","address1":"12 MG Road","phone":"9876543210",
					  "email":"mira@example.com","city":"Bengaluru","zip":"560001","province":"Karnataka","country_code":"IN"}}""", true))
			.andRespond(withSuccess("{\"message\":\"Order created successfully\",\"order_id\":1234567890,\"status_code\":\"200\"}",
					MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order?id=1234567890"))
			.andExpect(header("Accesstoken", "tok-1"))
			.andRespond(withSuccess("""
					[{"order_id":1234567890,"status":"In-Transit",
					 "shipping":{"awb":"AWB1","courier_provider_name":"Delhivery","tracking_link":"https://x"}}]""",
					MediaType.APPLICATION_JSON));

		assertThat(qikink.create(order())).isEqualTo(1234567890L);
		assertThat(qikink.statuses(List.of(1234567890L)))
			.containsExactly(new Qikink.Status(1234567890L, "In-Transit", "Delhivery", "AWB1"));
		server.verify();
	}

	@Test
	void aRefusalCarriesQikinksMessage() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order/create")).andRespond(withStatus(HttpStatus.BAD_REQUEST)
			.contentType(MediaType.APPLICATION_JSON).body("{\"error\":\"Invalid value for sku\",\"status_code\":\"400\"}"));

		assertThatThrownBy(() -> qikink.create(order())).isInstanceOf(Qikink.Rejected.class).hasMessage("Invalid value for sku");
	}

	@Test
	void aRefusedTokenIsReplacedOnce() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order/create")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
		server.expect(requestTo(BASE + "/api/token"))
			.andRespond(withSuccess(TOKEN.replace("tok-1", "tok-2"), MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order/create")).andExpect(header("Accesstoken", "tok-2"))
			.andRespond(withSuccess("{\"order_id\":7,\"status_code\":\"200\"}", MediaType.APPLICATION_JSON));

		assertThat(qikink.create(order())).isEqualTo(7L);
		server.verify();
	}

	@Test
	void aServerErrorOrTheRateLimitIsWorthTryingAgain() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order/create")).andRespond(withServerError());
		server.expect(requestTo(BASE + "/api/order/create")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

		assertThatThrownBy(() -> qikink.create(order())).isInstanceOf(Qikink.Unavailable.class);
		assertThatThrownBy(() -> qikink.create(order())).isInstanceOf(Qikink.Unavailable.class);
	}

	@Test
	void anOrderIsFoundByOurNumberWithOrWithoutQikinksPrefix() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order?order_reference_no=AD261206_39G97H"))
			.andRespond(withSuccess("{\"success\":true,\"data\":[{\"order_id\":99,\"number\":\"42_AD261206_39G97H\"}]}",
					MediaType.APPLICATION_JSON));

		assertThat(qikink.idOf("AD261206_39G97H")).contains(99L);
	}

	@Test
	void aLookupTheSandboxRefusesFindsNothing() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order?order_reference_no=AD261206_39G97H")).andRespond(withStatus(HttpStatus.BAD_REQUEST)
			.contentType(MediaType.APPLICATION_JSON).body("{\"error\":true,\"message\":\"Invalid parameter: order_reference_no\"}"));

		assertThat(qikink.idOf("AD261206_39G97H")).isEmpty();
	}

	@Test
	void theTokenIsReadFromQikinksPrettyPrintedAnswer() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess("""
				{
				    "ClientId": 42,
				    "Accesstoken": "tok-9",
				    "expires_in": 3600
				}""", MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order?id=5")).andExpect(header("Accesstoken", "tok-9"))
			.andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

		assertThat(qikink.statuses(List.of(5L))).isEmpty();
		server.verify();
	}

	@Test
	void aPlainLineIsACatalogueSkuWithPrintTypeOneAndNoDesigns() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order/create"))
			.andExpect(content().json("""
					{"line_items":[{"search_from_my_products":0,"print_type_id":"1","quantity":"1","sku":"MRnHs-Bk-L","price":"500.00"}]}"""))
			.andExpect(request -> assertThat(((org.springframework.mock.http.client.MockClientHttpRequest) request).getBodyAsString()).doesNotContain("designs"))
			.andRespond(withSuccess("{\"message\":\"Order created successfully\",\"order_id\":50027040,\"status_code\":\"200\"}",
					MediaType.APPLICATION_JSON));

		Qikink.Line plain = Qikink.Line.of("plain:MRnHs-Bk-L", 1, new BigDecimal("500"));
		assertThat(plain).isEqualTo(new Qikink.Line("MRnHs-Bk-L", 1, new BigDecimal("500"), true));
		assertThat(qikink.create(new Qikink.NewOrder("AD261207_ZBTNJK", true, new BigDecimal("500"), List.of(plain), order().address())))
			.isEqualTo(50027040L);
		server.verify();
	}

	@Test
	void aOneWordNameIsSentWithAnEmptyLastName() {
		server.expect(requestTo(BASE + "/api/token")).andRespond(withSuccess(TOKEN, MediaType.APPLICATION_JSON));
		server.expect(requestTo(BASE + "/api/order/create"))
			.andExpect(content().json("""
					{"shipping_address":{"first_name":"Mira","last_name":""}}"""))
			.andRespond(withSuccess("{\"message\":\"Order created successfully\",\"order_id\":51268896,\"status_code\":\"200\"}",
					MediaType.APPLICATION_JSON));

		Qikink.Address to = order().address();
		Qikink.Address oneWord = new Qikink.Address("Mira", null, to.line1(), null, to.phone(), to.email(), to.city(), to.zip(),
				to.province(), to.countryCode());
		assertThat(qikink.create(new Qikink.NewOrder("AD261207_ZBTNJK", true, new BigDecimal("1598"), order().lines(), oneWord)))
			.isEqualTo(51268896L);
		server.verify();
	}

	@Test
	void noSecretInTheSettingsText() {
		assertThat(new QikinkProperties(true, BASE, "42", "s3cret", "A=B").toString()).doesNotContain("s3cret");
	}

	private static Qikink.NewOrder order() {
		return new Qikink.NewOrder("AD261206_39G97H", true, new BigDecimal("1598"),
				List.of(Qikink.Line.of("QK-TEE", 2, new BigDecimal("799"))), new Qikink.Address("Mira", "Das", "12 MG Road", null,
						"9876543210", "mira@example.com", "Bengaluru", "560001", "Karnataka", "IN"));
	}

}
