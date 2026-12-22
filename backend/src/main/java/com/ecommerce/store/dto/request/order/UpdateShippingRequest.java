package com.ecommerce.store.dto.request.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateShippingRequest(@NotBlank @Size(max = 64) String shippingMethod, @Size(max = 100) String trackingNumber) {
}
