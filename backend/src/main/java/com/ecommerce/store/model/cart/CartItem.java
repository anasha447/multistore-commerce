package com.ecommerce.store.model.cart;

import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.ecommerce.store.model.BaseEntity;

@Entity
@Table(name = "cart_items")
@Getter
@Setter
@NoArgsConstructor
public class CartItem extends BaseEntity {

	private Long cartId;

	private Long variantId;

	private int quantity;

	private Instant addedAt;

}
