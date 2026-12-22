package com.ecommerce.store.model.engagement;

import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.ecommerce.store.model.BaseEntity;

@Entity
@Table(name = "wishlists")
@Getter
@Setter
@NoArgsConstructor
public class Wishlist extends BaseEntity {

	private Long userId;

	private Instant createdAt;

}
