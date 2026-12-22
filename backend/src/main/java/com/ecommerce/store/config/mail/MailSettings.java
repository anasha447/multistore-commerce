package com.ecommerce.store.config.mail;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * What a mail says about the store: whose look it has, its name, where its pages are, who it is from, and where staff alerts go.
 * Links are built on {@code publicUrl}, never on the address a request came in on.
 */
@Validated
@ConfigurationProperties("store.mail")
public record MailSettings(@NotBlank String look, @NotBlank String storeName, @NotBlank String publicUrl, @NotBlank String from, String staffAlert) {

	/** The name under which a mail carries its logo: {@code <img src="cid:logo">}. */
	public static final String LOGO = "logo";

	/** The adventure store has its own words and colours; any other store has Matessa's. */
	public boolean adventure() {
		return "adventure".equals(look);
	}

	/** {@code publicUrl} without a trailing slash, followed by the path. */
	public String link(String path) {
		String base = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
		return base + path;
	}

}
