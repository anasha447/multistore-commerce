package com.ecommerce.store.dto.response.fulfilment;

/** A product on the console's Print on demand page: how many of its active variants Qikink makes (ADR-0024). */
public record FulfilmentProductResponse(Long productId, String name, String imageUrl, boolean active, int variants, int linked) {
}
