package com.ecommerce.store.config.fulfilment;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Qikink, the print-on-demand maker of the adventure store (ADR-0020). Off unless switched on, and refused in any
 * other store.
 *
 * @param skus only read once, to fill an empty link table (ADR-0024); the links live in Postgres and are edited in the
 * console. Our SKU and the Qikink "My Products" SKU, as {@code OUR-SKU=QIKINK-SKU,OTHER=THEIRS}; a Qikink catalogue
 * SKU sent unprinted is written {@code OUR-SKU=plain:MRnHs-Bk-L} (the sandbox knows no "My Products")
 */
@ConfigurationProperties("store.qikink")
public record QikinkProperties(@DefaultValue("false") boolean enabled,
		@DefaultValue("https://sandbox.qikink.com") String baseUrl, String clientId, String clientSecret, String skus) {

	/** Which of our SKUs Qikink makes, and its SKU for each. A malformed pair stops the start. */
	public Map<String, String> skuMap() {
		Map<String, String> map = new LinkedHashMap<>();
		if (skus == null || skus.isBlank()) {
			return map;
		}
		for (String pair : skus.split(",")) {
			if (pair.isBlank()) {
				continue;
			}
			int equals = pair.indexOf('=');
			if (equals <= 0 || equals == pair.length() - 1) {
				throw new IllegalStateException("QIKINK_SKUS: \"" + pair.strip() + "\" is not OUR-SKU=QIKINK-SKU");
			}
			map.put(pair.substring(0, equals).strip(), pair.substring(equals + 1).strip());
		}
		return map;
	}

	/** Never the secret. */
	@Override
	public String toString() {
		return "QikinkProperties[enabled=" + enabled + ", baseUrl=" + baseUrl + ", skus=" + skuMap().size() + "]";
	}

}
