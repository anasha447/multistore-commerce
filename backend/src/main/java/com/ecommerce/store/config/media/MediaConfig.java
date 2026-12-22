package com.ecommerce.store.config.media;

import java.nio.file.Path;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;

@Configuration
class MediaConfig {

	@Bean
	ObjectStore objectStore(MediaProperties media) {
		return switch (media.store()) {
			case LOCAL -> new LocalFolderStore(Path.of(media.folder()));
			case R2 -> {
				Assert.hasText(media.r2Endpoint(), "R2_ENDPOINT is needed with MEDIA_STORE=r2");
				Assert.hasText(media.r2Bucket(), "R2_BUCKET is needed with MEDIA_STORE=r2");
				Assert.hasText(media.r2AccessKey(), "R2_ACCESS_KEY is needed with MEDIA_STORE=r2");
				Assert.hasText(media.r2SecretKey(), "R2_SECRET_KEY is needed with MEDIA_STORE=r2");
				yield new R2Store(media.r2Endpoint(), media.r2Bucket(), media.r2AccessKey(), media.r2SecretKey());
			}
		};
	}

}
