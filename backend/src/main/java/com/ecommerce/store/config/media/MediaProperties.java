package com.ecommerce.store.config.media;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import com.ecommerce.store.model.enums.ObjectStoreKind;

/** Where images go. The R2 settings matter only with store R2. */
@ConfigurationProperties("store.media")
public record MediaProperties(@DefaultValue("local") ObjectStoreKind store, @DefaultValue("media") String folder,
		String r2Endpoint, String r2Bucket, String r2AccessKey, String r2SecretKey) {
}
