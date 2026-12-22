package com.ecommerce.store.dto.response.account;

public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {
}
