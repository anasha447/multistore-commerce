package com.ecommerce.store.dto.request.engagement;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ContactQueryRequest(@NotBlank @Email @Size(max = 320) String email, @NotBlank @Size(max = 120) String queryType,
		@NotBlank @Size(max = 4000) String message) {
}
