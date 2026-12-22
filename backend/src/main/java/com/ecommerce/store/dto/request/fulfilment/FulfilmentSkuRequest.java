package com.ecommerce.store.dto.request.fulfilment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Links a variant to the maker's SKU (ADR-0024); {@code plain} null is false. */
public record FulfilmentSkuRequest(
		@NotBlank @Size(max = 60) @Pattern(regexp = "\\s*[A-Za-z0-9._-]+\\s*", message = "letters, digits, dots, dashes and underscores only") String qikinkSku,
		Boolean plain) {
}
