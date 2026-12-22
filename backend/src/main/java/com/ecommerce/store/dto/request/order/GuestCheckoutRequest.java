package com.ecommerce.store.dto.request.order;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.ecommerce.store.dto.request.cart.CartItemRequest;
import com.ecommerce.store.model.enums.PaymentMethod;

/** A guest's basket from the browser, with the email the order and its tracking are known by. */
public record GuestCheckoutRequest(@NotBlank @Email @Size(max = 255) String guestEmail,
		@NotEmpty @Size(max = 50) List<@Valid @NotNull CartItemRequest> items, @NotNull @Valid ShippingAddressRequest shippingAddress,
		@NotNull PaymentMethod paymentMethod, @Size(max = 64) String couponCode, @Size(max = 64) String shippingMethod) {
}
