package com.ecommerce.store.controller.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;

/** Creates a category for tests of what lives in one. */
public final class CategoryTestsSupport {

	private CategoryTestsSupport() {
	}

	public static long create(Api api, String staff, Long parentId) {
		Answer answer = api.post("/api/categories", CategoryTests.body(parentId, "Category", CategoryTests.slug(), 0), staff);
		assertThat(answer.status()).as(answer.text()).isEqualTo(201);
		return answer.json().get("id").asLong();
	}

}
