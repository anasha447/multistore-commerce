package com.ecommerce.store.controller.catalog;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People;

@IntegrationTest
class ProductImageTests {

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private Environment environment;

	private final HttpClient client = HttpClient.newHttpClient();

	@Test
	void imagesAreListedByOrderThenAgeWithOnePrimary() {
		String staff = people.manager().accessToken();
		long product = product(staff);
		long second = add(staff, product, "https://cdn.example.com/b.jpg", 2, true);
		long first = add(staff, product, "https://cdn.example.com/a.jpg", 1, false);
		long third = add(staff, product, "https://cdn.example.com/c.jpg", 2, true);
		JsonNode listed = api.get(images(product), null).json();
		assertShape(listed, "List<ProductImageResponse>");
		assertThat(ProductTests.ids(listed)).containsExactly(first, second, third);
		assertThat(listed.get(1).get("primary").asBoolean()).as("a new primary clears the others").isFalse();
		assertThat(listed.get(2).get("primary").asBoolean()).isTrue();

		Answer changed = api.put("/api/images/" + first, image(null, "https://cdn.example.com/a2.jpg", 9, true), staff);
		assertThat(changed.status()).isEqualTo(200);
		assertThat(api.get(images(product), null).json()).filteredOn(node -> node.get("primary").asBoolean()).hasSize(1);
	}

	@Test
	void theAddressAndTheVariantAreChecked() {
		String staff = people.manager().accessToken();
		long product = product(staff);
		long other = product(staff);
		long otherVariant = api.get(ProductTests.PATH + "/" + other + "/variants", null).json().get(0).get("id").asLong();
		for (String bad : new String[] { "http://cdn.example.com/a.jpg", "https://cdn example.com/a.jpg", "/media/adventure/"
				+ "0123456789abcdef0123456789abcdef.webp", "javascript:alert(1)" }) {
			Answer refused = api.post(images(product), image(null, bad, 0, false), staff);
			assertThat(refused.status()).as(bad).isEqualTo(400);
			assertThat(refused.message()).isEqualTo("Image URL must be an upload from this store or an https:// address");
		}
		Answer wrongVariant = api.post(images(product), image(otherVariant, "https://cdn.example.com/a.jpg", 0, false), staff);
		assertThat(wrongVariant.status()).isEqualTo(400);
		assertThat(wrongVariant.message()).isEqualTo("Variant " + otherVariant + " does not belong to product " + product);
		assertThat(api.get(images(1_000_000_000_000_001L), null).status()).isEqualTo(404);
	}

	@Test
	void anUploadIsStoredAsWebpAndServed() throws Exception {
		String staff = people.manager().accessToken();
		long product = product(staff);
		HttpResponse<String> answer = upload(staff, product, png(), Map.of("altText", "The tin", "primary", "true"));
		assertThat(answer.statusCode()).as(answer.body()).isEqualTo(201);
		JsonNode image = JsonMapper.builder().build().readTree(answer.body());
		assertShape(image, "ProductImageResponse");
		String url = image.get("url").asString();
		assertThat(url).matches("/media/matessa/[0-9a-f]{32}\\.webp");
		assertThat(image.get("primary").asBoolean()).isTrue();
		assertThat(image.get("altText").asString()).isEqualTo("The tin");
		assertThat(get(url).statusCode()).isEqualTo(200);

		assertThat(api.delete("/api/images/" + image.get("id").asLong(), staff).status()).isEqualTo(204);
		assertThat(get(url).statusCode()).as("the file goes after the commit").isEqualTo(404);
	}

	@Test
	void aFailedConversionLeavesNoRow() throws Exception {
		String staff = people.manager().accessToken();
		long product = product(staff);
		HttpResponse<String> answer = upload(staff, product, "not an image".getBytes(StandardCharsets.UTF_8), Map.of());
		assertThat(answer.statusCode()).isEqualTo(415);
		assertThat(answer.body()).contains("Unsupported or corrupt image file. Upload a PNG, JPEG, or WebP.");
		assertThat(jdbc.sql("select count(*) from product_images where product_id = ?").param(product).query(Integer.class).single())
			.isZero();
	}

	@Test
	void uploadsAreLimitedInSizeAndKind() throws Exception {
		String staff = people.manager().accessToken();
		long product = product(staff);
		HttpResponse<String> tooLarge = upload(staff, product, new byte[9 * 1024 * 1024], Map.of());
		assertThat(tooLarge.statusCode()).isEqualTo(413);
		assertThat(tooLarge.body()).contains("Image exceeds the 8 MB upload limit.");
		Answer notMultipart = api.post(images(product) + "/upload", Map.of("file", "x"), staff);
		assertThat(notMultipart.status()).isEqualTo(415);
	}

	@Test
	void aFileStaysWhileAnotherImageUsesIt() throws Exception {
		String staff = people.manager().accessToken();
		long product = product(staff);
		HttpResponse<String> answer = upload(staff, product, png(), Map.of());
		JsonNode first = JsonMapper.builder().build().readTree(answer.body());
		String url = first.get("url").asString();
		long copy = add(staff, product, url, 1, false);
		api.delete("/api/images/" + first.get("id").asLong(), staff);
		assertThat(get(url).statusCode()).isEqualTo(200);
		api.delete("/api/images/" + copy, staff);
		assertThat(get(url).statusCode()).isEqualTo(404);
	}

	private long add(String staff, long product, String url, int order, boolean primary) {
		Answer answer = api.post(images(product), image(null, url, order, primary), staff);
		assertThat(answer.status()).as(answer.text()).isEqualTo(201);
		return answer.json().get("id").asLong();
	}

	private long product(String staff) {
		long category = CategoryTestsSupport.create(api, staff, null);
		return api.post(ProductTests.PATH, ProductTests.body(category, "Pictured", ProductTests.slug(), "10", 1), staff)
			.json().get("id").asLong();
	}

	private static String images(long product) {
		return ProductTests.PATH + "/" + product + "/images";
	}

	private static Map<String, Object> image(Long variantId, String url, int order, boolean primary) {
		Map<String, Object> body = new HashMap<>();
		body.put("variantId", variantId);
		body.put("url", url);
		body.put("altText", "A picture");
		body.put("displayOrder", order);
		body.put("primary", primary);
		return body;
	}

	private HttpResponse<String> upload(String token, long product, byte[] file, Map<String, String> fields)
			throws IOException, InterruptedException {
		String boundary = "----" + UUID.randomUUID();
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		for (Map.Entry<String, String> field : fields.entrySet()) {
			body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field.getKey() + "\"\r\n\r\n"
					+ field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
		}
		body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"tin.png\"\r\n"
				+ "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
		body.write(file);
		body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
		HttpRequest request = HttpRequest.newBuilder(uri(images(product) + "/upload"))
			.header("X-Tenant-ID", "matessa")
			.header("X-Forwarded-For", Api.address())
			.header("Authorization", "Bearer " + token)
			.header("Content-Type", "multipart/form-data; boundary=" + boundary)
			.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
			.build();
		return client.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<byte[]> get(String path) throws IOException, InterruptedException {
		return client.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.ofByteArray());
	}

	private URI uri(String path) {
		return URI.create("http://localhost:" + environment.getProperty("local.server.port") + path);
	}

	private static byte[] png() throws IOException {
		BufferedImage image = new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageIO.write(image, "png", bytes);
		return bytes.toByteArray();
	}

}
