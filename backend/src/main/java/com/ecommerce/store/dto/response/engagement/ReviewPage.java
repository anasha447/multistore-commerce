package com.ecommerce.store.dto.response.engagement;

import java.util.List;

/** A page of reviews as cached: the content and the total, rebuilt into a Page by the service. */
public record ReviewPage(List<ReviewResponse> content, long totalElements) {
}
