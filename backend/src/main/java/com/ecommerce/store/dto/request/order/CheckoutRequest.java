package com.ecommerce.store.dto.request.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.ecommerce.store.model.enums.PaymentMethod;

/** The signed-in customer's cart becomes the order. A blank coupon code means none. */
public record CheckoutRequest(@NotNull @Valid ShippingAddressRequest shippingAddress, @NotNull PaymentMethod paymentMethod,
		@Size(max = 64) String couponCode, @Size(max = 64) String shippingMethod) {
}
