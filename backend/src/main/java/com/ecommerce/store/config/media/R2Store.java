package com.ecommerce.store.config.media;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/** Cloudflare R2 through the S3 protocol, one bucket per store. 5 s to connect, 15 s per call (ARCHITECTURE). */
class R2Store implements ObjectStore {

	private final S3Client s3;

	private final String bucket;

	R2Store(String endpoint, String bucket, String accessKey, String secretKey) {
		this.bucket = bucket;
		this.s3 = S3Client.builder()
			.endpointOverride(URI.create(endpoint))
			.region(Region.of("auto"))
			.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
			.httpClientBuilder(UrlConnectionHttpClient.builder()
				.connectionTimeout(Duration.ofSeconds(5))
				.socketTimeout(Duration.ofSeconds(15)))
			.overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(15)))
			// R2 is not AWS: only the checksums the protocol requires, and paths instead of bucket host names
			.requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
			.responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
			.forcePathStyle(true)
			.build();
	}

	@Override
	public void put(String key, byte[] content, String contentType) {
		try {
			s3.putObject(request -> request.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(content));
		}
		catch (SdkException ex) {
			throw new ObjectStoreException("Could not store " + key, ex);
		}
	}

	@Override
	public Optional<byte[]> get(String key) {
		try {
			return Optional.of(s3.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray());
		}
		catch (NoSuchKeyException ex) {
			return Optional.empty();
		}
		catch (SdkException ex) {
			throw new ObjectStoreException("Could not read " + key, ex);
		}
	}

	@Override
	public void delete(String key) {
		try {
			s3.deleteObject(request -> request.bucket(bucket).key(key));
		}
		catch (SdkException ex) {
			throw new ObjectStoreException("Could not delete " + key, ex);
		}
	}

}
