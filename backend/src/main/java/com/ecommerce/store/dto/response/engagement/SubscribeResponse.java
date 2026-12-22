package com.ecommerce.store.dto.response.engagement;

/** couponCode is null for a repeat sign-up: an existing code is never revealed. */
public record SubscribeResponse(String email, String couponCode, int discountPercent, String message) {
}
