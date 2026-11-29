package com.ecommerce.store.model;

import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "wishlist_items")
@Getter
@Setter
@NoArgsConstructor
public class WishlistItem extends BaseEntity {

	private Long wishlistId;

	private Long variantId;

	private Instant addedAt;

}
