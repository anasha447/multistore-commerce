package com.ecommerce.store.config.media;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * The R2 adapter against a real S3 server, spoken to the way R2 is. MinIO no longer publishes images, so Adobe's S3Mock
 * plays the server; it accepts any key.
 */
class R2StoreTests {

	private static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:5.2.3").withExposedPorts(9090)
		.waitingFor(Wait.forHttp("/").forPort(9090));

	private static R2Store store;

	@BeforeAll
	static void start() {
		S3.start();
		String endpoint = "http://" + S3.getHost() + ":" + S3.getMappedPort(9090);
		try (S3Client admin = S3Client.builder()
			.endpointOverride(URI.create(endpoint))
			.region(Region.of("auto"))
			.forcePathStyle(true)
			.httpClientBuilder(UrlConnectionHttpClient.builder())
			.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
			.build()) {
			admin.createBucket(request -> request.bucket("matessa-media"));
		}
		store = new R2Store(endpoint, "matessa-media", "test", "test");
	}

	@AfterAll
	static void stop() {
		S3.stop();
	}

	@Test
	void storesReadsAndDeletes() {
		byte[] content = "RIFF....WEBP".getBytes(StandardCharsets.US_ASCII);
		store.put("matessa/0123456789abcdef0123456789abcdef.webp", content, "image/webp");
		assertThat(store.get("matessa/0123456789abcdef0123456789abcdef.webp")).hasValue(content);
		store.delete("matessa/0123456789abcdef0123456789abcdef.webp");
		assertThat(store.get("matessa/0123456789abcdef0123456789abcdef.webp")).isEmpty();
	}

	@Test
	void aMissingFileIsEmptyNotAnError() {
		assertThat(store.get("matessa/ffffffffffffffffffffffffffffffff.webp")).isEmpty();
	}

}
