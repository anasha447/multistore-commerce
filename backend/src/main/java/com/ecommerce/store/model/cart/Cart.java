package com.ecommerce.store.model.cart;

import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.ecommerce.store.model.BaseEntity;

/** One per account, created when first needed. */
@Entity
@Table(name = "carts")
@Getter
@Setter
@NoArgsConstructor
public class Cart extends BaseEntity {

	private Long userId;

	private Instant createdAt;

	private Instant updatedAt;

}
