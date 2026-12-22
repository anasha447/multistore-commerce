package com.ecommerce.store.dto.request.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateStaffRequest(@NotBlank @Email @Size(max = 255) String email,
		@NotBlank @Size(min = 8, max = 100) String password, @NotBlank @Size(max = 255) String firstName,
		@NotBlank @Size(max = 255) String lastName, @Size(max = 50) String phone) {
}
