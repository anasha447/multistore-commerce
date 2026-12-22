package com.ecommerce.store.dto.request.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Kept with the order as it was given; the order's state is used by the dashboards. */
public record ShippingAddressRequest(@NotBlank @Size(max = 255) String recipientName, @NotBlank @Size(max = 255) String line1,
		@Size(max = 255) String line2, @NotBlank @Size(max = 100) String city, @Size(max = 80) String state,
		@NotBlank @Size(max = 20) String postalCode, @NotBlank @Size(max = 100) String country, @Size(max = 30) String phone) {
}
