package com.ecommerce.store.config.fulfilment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Qikink over HTTPS. One token is kept in memory and replaced shortly before it ends, or at once when Qikink refuses
 * it. Nothing secret, and no address, is ever logged.
 */
@Slf4j
class QikinkClient implements Qikink {

	/** A token is replaced this long before Qikink says it ends. */
	private static final Duration MARGIN = Duration.ofMinutes(2);

	private static final int MAX_IDS = 10;

	private final RestClient http;

	private final String clientId;

	private final String clientSecret;

	private final JsonMapper json;

	private final Clock clock;

	private String token;

	private Instant tokenEnds = Instant.MIN;

	QikinkClient(RestClient.Builder http, QikinkProperties settings, JsonMapper json, Clock clock) {
		this.http = http.baseUrl(settings.baseUrl()).build();
		this.clientId = settings.clientId();
		this.clientSecret = settings.clientSecret();
		this.json = json;
		this.clock = clock;
	}

	@Override
	public long create(NewOrder order) {
		JsonNode answer = call(HttpMethod.POST, uri -> uri.path("/api/order/create").build(), body(order));
		if (answer.hasNonNull("order_id")) {
			return answer.get("order_id").asLong();
		}
		throw new Rejected(message(answer));
	}

	/**
	 * Through {@code /api/order}, the one order route the sandbox has (its {@code /api/order/list} does not exist).
	 * The sandbox refuses a lookup by number; then nothing is known.
	 */
	@Override
	public Optional<Long> idOf(String reference) {
		JsonNode answer;
		try {
			answer = call(HttpMethod.GET, uri -> uri.path("/api/order").queryParam("order_reference_no", reference).build(), null);
		}
		catch (Rejected ex) {
			return Optional.empty();
		}
		for (JsonNode order : orders(answer)) {
			String number = order.path("number").asString("");
			if (number.equals(reference) || number.endsWith("_" + reference)) {
				return Optional.of(order.path("order_id").asLong());
			}
		}
		return Optional.empty();
	}

	/** One call per order: the sandbox fails on {@code ids} and on {@code params}, and plain {@code id} works on both. */
	@Override
	public List<Status> statuses(Collection<Long> ids) {
		if (ids.size() > MAX_IDS) {
			throw new IllegalArgumentException("At most " + MAX_IDS + " ids a call");
		}
		List<Status> found = new ArrayList<>();
		for (long id : ids) {
			JsonNode answer = call(HttpMethod.GET, uri -> uri.path("/api/order").queryParam("id", id).build(), null);
			for (JsonNode order : orders(answer)) {
				if (order.path("order_id").asLong() != id) {
					continue;
				}
				JsonNode shipping = order.path("shipping");
				found.add(new Status(id, order.path("status").asString(""), text(shipping.path("courier_provider_name")),
						text(shipping.path("awb"))));
			}
		}
		return found;
	}

	/** {@code /api/order} answers with the list itself; the documented list route wraps it in {@code data}. */
	private static JsonNode orders(JsonNode answer) {
		return answer.isArray() ? answer : answer.path("data");
	}

	/** The request body, field for field as Qikink documents it: an unknown field is refused. */
	private static Map<String, Object> body(NewOrder order) {
		Map<String, Object> address = new LinkedHashMap<>();
		Address to = order.address();
		address.put("first_name", to.firstName());
		// Always present: Qikink answers 500 when last_name is missing, and accepts it empty.
		address.put("last_name", to.lastName() == null ? "" : to.lastName().strip());
		address.put("address1", to.line1());
		if (to.line2() != null && !to.line2().isBlank()) {
			address.put("address2", to.line2());
		}
		address.put("phone", to.phone());
		address.put("email", to.email());
		address.put("city", to.city());
		address.put("zip", to.zip());
		address.put("province", to.province());
		address.put("country_code", to.countryCode());

		List<Map<String, Object>> lines = order.lines().stream().map(line -> {
			Map<String, Object> item = new LinkedHashMap<>();
			// plain: print type 1 and no designs field at all (the sandbox refuses an empty one, despite the docs)
			item.put("search_from_my_products", line.plain() ? 0 : 1);
			if (line.plain()) {
				item.put("print_type_id", "1");
			}
			item.put("quantity", String.valueOf(line.quantity()));
			item.put("sku", line.sku());
			item.put("price", money(line.unitPrice()));
			return item;
		}).toList();

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("order_number", order.reference());
		body.put("qikink_shipping", "1");
		body.put("gateway", order.cashOnDelivery() ? "COD" : "Prepaid");
		body.put("total_order_value", money(order.total()));
		body.put("line_items", lines);
		body.put("shipping_address", address);
		return body;
	}

	private JsonNode call(HttpMethod method, Function<UriBuilder, URI> uri, Object body) {
		for (int attempt = 1;; attempt++) {
			String used = token();
			Answer answer;
			try {
				RestClient.RequestBodySpec request = http.method(method).uri(uri).header("ClientId", clientId)
					.header("Accesstoken", used).accept(MediaType.APPLICATION_JSON);
				if (body != null) {
					request.contentType(MediaType.APPLICATION_JSON).body(body);
				}
				answer = request.exchange((sent, response) -> new Answer(response.getStatusCode().value(),
						read(StreamUtils.copyToByteArray(response.getBody()))));
			}
			catch (RestClientException ex) {
				throw new Unavailable("Qikink could not be reached", ex);
			}
			if ((answer.status() == 401 || answer.status() == 403) && attempt == 1) {
				forget(used);
				continue;
			}
			if (answer.status() == 429 || answer.status() >= 500) {
				throw new Unavailable("Qikink answered " + answer.status());
			}
			if (answer.status() >= 400) {
				throw new Rejected(message(answer.body()));
			}
			return answer.body();
		}
	}

	private synchronized String token() {
		if (token != null && clock.instant().isBefore(tokenEnds)) {
			return token;
		}
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("ClientId", clientId);
		form.add("client_secret", clientSecret);
		Answer answer;
		try {
			answer = http.post().uri("/api/token").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
				.exchange((sent, response) -> new Answer(response.getStatusCode().value(),
						read(StreamUtils.copyToByteArray(response.getBody()))));
		}
		catch (RestClientException ex) {
			throw new Unavailable("Qikink could not be reached for a token", ex);
		}
		if (answer.status() != 200 || !answer.body().hasNonNull("Accesstoken")) {
			log.warn("Qikink gave no token ({}): check QIKINK_CLIENT_ID, QIKINK_CLIENT_SECRET and QIKINK_BASE_URL", answer.status());
			throw new Unavailable("Qikink gave no token (" + answer.status() + ")");
		}
		token = answer.body().get("Accesstoken").asString();
		tokenEnds = clock.instant().plusSeconds(answer.body().path("expires_in").asLong(3600)).minus(MARGIN);
		return token;
	}

	private synchronized void forget(String used) {
		if (used.equals(token)) {
			token = null;
		}
	}

	private JsonNode read(byte[] bytes) {
		if (bytes.length == 0) {
			return json.createObjectNode();
		}
		try {
			return json.readTree(bytes);
		}
		catch (RuntimeException ex) {
			// a proxy's HTML page, say: worth trying again, and never quoted
			throw new Unavailable("Qikink answered something that is not JSON", ex);
		}
	}

	/** Qikink's own words, cut to what the fulfilment row keeps. */
	private static String message(JsonNode answer) {
		String text = answer.path("error").isString() ? answer.path("error").asString()
				: answer.path("message").asString("Qikink refused the order");
		return (text.length() > 300) ? text.substring(0, 300) : text;
	}

	private static String text(JsonNode node) {
		String text = node.isNull() || node.isMissingNode() ? null : node.asString();
		return (text == null || text.isBlank()) ? null : text.strip();
	}

	private static String money(BigDecimal amount) {
		return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}

	private record Answer(int status, JsonNode body) {
	}

}
