package com.ecommerce.store.dto.request.engagement;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubscribeRequest(@NotBlank @Email @Size(max = 320) String email) {
}
