package com.ecommerce.store.controller.engagement;

import static com.ecommerce.store.contract.Shape.assertShape;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import com.ecommerce.store.Api.Answer;
import com.ecommerce.store.Api;
import com.ecommerce.store.IntegrationTest;
import com.ecommerce.store.People.Person;
import com.ecommerce.store.People;
import com.ecommerce.store.SqlCounter;
import com.ecommerce.store.controller.order.CheckoutTests.Shop;

@IntegrationTest
class WishlistTests {

	private static final String WISHLIST = "/api/wishlist";

	@Autowired
	private Api api;

	@Autowired
	private People people;

	@Autowired
	private SqlCounter sql;

	@Test
	void aWishlistIsCreatedOnFirstUseNewestFirstAndCached() {
		Person shopper = people.customer();
		String token = shopper.accessToken();
		JsonNode empty = api.get(WISHLIST, token).json();
		assertShape(empty, "WishlistResponse");
		assertThat(empty.get("userId").asLong()).isEqualTo(shopper.id());
		assertThat(empty.get("items")).isEmpty();

		long first = variant();
		long second = variant();
		Answer added = api.post(WISHLIST + "/items", Map.of("productVariantId", first), token);
		assertThat(added.status()).isEqualTo(201);
		assertShape(added.json(), "WishlistItemResponse");
		api.post(WISHLIST + "/items", Map.of("productVariantId", second), token);
		JsonNode listed = api.get(WISHLIST, token).json();
		assertThat(listed.get("items").findValuesAsString("productVariantId")).containsExactly(String.valueOf(second),
				String.valueOf(first));
		assertThat(sql.during(() -> api.get(WISHLIST, token))).as("from Redis").isZero();

		Answer again = api.post(WISHLIST + "/items", Map.of("productVariantId", first), token);
		assertThat(again.status()).isEqualTo(409);
		assertThat(again.message()).isEqualTo("Variant already in wishlist: " + first);
		Answer unknown = api.post(WISHLIST + "/items", Map.of("productVariantId", 1_000_000_000_000_001L), token);
		assertThat(unknown.status()).isEqualTo(400);
	}

	@Test
	void itemsAreRemovedOnlyByTheirOwnerAndNeverShownToAnother() {
		String owner = people.customer().accessToken();
		String other = people.customer().accessToken();
		long item = api.post(WISHLIST + "/items", Map.of("productVariantId", variant()), owner).json().get("id").asLong();
		assertThat(api.get(WISHLIST, other).json().get("items")).isEmpty();
		Answer theirs = api.delete(WISHLIST + "/items/" + item, other);
		assertThat(theirs.status()).isEqualTo(404);
		assertThat(theirs.message()).isEqualTo("Wishlist item not found: " + item);
		assertThat(api.delete(WISHLIST + "/items/" + item, owner).status()).isEqualTo(204);
		assertThat(api.get(WISHLIST, owner).json().get("items")).as("cleared after the commit").isEmpty();
		assertThat(api.get(WISHLIST, null).status()).isEqualTo(401);
	}

	private long variant() {
		return Shop.variantOf(api, Shop.product(api, people.manager().accessToken(), 20, 2));
	}

}
