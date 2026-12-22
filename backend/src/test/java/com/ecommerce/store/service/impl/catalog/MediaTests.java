package com.ecommerce.store.service.impl.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.service.interfaces.catalog.MediaService;

@IntegrationTest
class MediaTests {

	@Autowired
	private MediaService media;

	@Autowired
	private MediaServiceImpl impl;

	@Autowired
	private Environment environment;

	private final HttpClient client = HttpClient.newHttpClient();

	@Test
	void anyReadableImageIsStoredAsWebpAndServedForAYear() throws Exception {
		for (String format : List.of("png", "jpg", "webp")) {
			String url = media.store(image(format, 300, 200, true));
			assertThat(url).matches("/media/matessa/[0-9a-f]{32}\\.webp");
			HttpResponse<byte[]> answer = get(url);
			assertThat(answer.statusCode()).isEqualTo(200);
			assertThat(answer.headers().firstValue("Content-Type")).hasValue("image/webp");
			assertThat(answer.headers().firstValue("Cache-Control").orElseThrow()).contains("max-age=31536000", "public", "immutable");
			byte[] body = answer.body();
			assertThat(new String(body, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("RIFF");
			assertThat(new String(body, 8, 4, StandardCharsets.US_ASCII)).isEqualTo("WEBP");
			BufferedImage back = ImageIO.read(new ByteArrayInputStream(body));
			assertThat(back.getWidth()).as(format).isEqualTo(300);
			assertThat(back.getHeight()).isEqualTo(200);
		}
	}

	@Test
	void whatCannotBeAnImageIsRefused() throws Exception {
		refused(new byte[0], 400, "No image file was provided.");
		refused("not an image at all".getBytes(StandardCharsets.UTF_8), 415,
				"Unsupported or corrupt image file. Upload a PNG, JPEG, or WebP.");
		byte[] truncated = Arrays.copyOf(image("png", 300, 200, false), 120);
		refused(truncated, 415, "Unsupported or corrupt image file. Upload a PNG, JPEG, or WebP.");
		refused(image("png", 4097, 1, false), 400, "Image exceeds 4096 pixels on a side.");
		refused(new byte[8 * 1024 * 1024 + 1], 413, "Image exceeds the 8 MB upload limit.");
	}

	@Test
	void oneImageIsDecodedAtATime() throws Exception {
		byte[] upload = image("png", 1200, 900, false);
		impl.mostAtOnce.set(0);
		CountDownLatch go = new CountDownLatch(1);
		try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
			List<Future<String>> uploads = new ArrayList<>();
			for (int i = 0; i < 6; i++) {
				uploads.add(pool.submit(() -> {
					go.await();
					return media.store(upload);
				}));
			}
			go.countDown();
			for (Future<String> stored : uploads) {
				assertThat(stored.get()).startsWith("/media/matessa/");
			}
		}
		assertThat(impl.mostAtOnce.get()).isEqualTo(1);
	}

	@Test
	void onlyThisStoresAddressesAreServed() throws Exception {
		String url = media.store(image("png", 10, 10, false));
		String file = url.substring(url.lastIndexOf('/') + 1);
		assertThat(get("/media/adventure/" + file).statusCode()).isEqualTo(404);
		assertThat(get("/media/matessa/" + file.replace(".webp", ".png")).statusCode()).isEqualTo(404);
		assertThat(get("/media/matessa/0123456789abcdef0123456789abcdef.webp").statusCode()).isEqualTo(404);
		assertThat(media.isOwn(url)).isTrue();
		assertThat(media.isOwn("/media/adventure/" + file)).isFalse();
		assertThat(media.isOwn("https://cdn.example.com/x.webp")).isFalse();
	}

	@Test
	void aRemovedImageIsGone() throws Exception {
		String url = media.store(image("png", 10, 10, false));
		media.remove(url);
		media.remove(url);
		assertThat(get(url).statusCode()).isEqualTo(404);
	}

	private void refused(byte[] upload, int status, String message) {
		assertThatExceptionOfType(ApiException.class).isThrownBy(() -> media.store(upload))
			.satisfies(ex -> assertThat(ex.getStatus().value()).isEqualTo(status))
			.withMessage(message);
	}

	private HttpResponse<byte[]> get(String path) throws IOException, InterruptedException {
		URI uri = URI.create("http://localhost:" + environment.getProperty("local.server.port") + path);
		return client.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofByteArray());
	}

	static byte[] image(String format, int width, int height, boolean alpha) throws IOException {
		boolean withAlpha = alpha && !format.equals("jpg");
		BufferedImage image = new BufferedImage(width, height, withAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(new Color(62, 95, 45, withAlpha ? 200 : 255));
		graphics.fillRect(0, 0, width, height);
		graphics.setColor(new Color(242, 99, 35));
		graphics.fillOval(width / 4, height / 4, width / 2, height / 2);
		graphics.dispose();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		assertThat(ImageIO.write(image, format, bytes)).as("a writer for " + format).isTrue();
		return bytes.toByteArray();
	}

}
