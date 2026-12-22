package com.ecommerce.store.dto.response.catalog;

import java.util.List;

/** A page of products as the cache keeps it; the service turns it back into a page. */
public record ProductPage(List<ProductResponse> content, long totalElements) {
}
