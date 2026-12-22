package com.ecommerce.store.dto.request.order;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A guest cancels with the same proof that lets them track: the order number and the email it was placed with. */
public record TrackCancelRequest(@NotBlank @Size(max = 40) String number, @NotBlank @Email @Size(max = 255) String email) {
}
