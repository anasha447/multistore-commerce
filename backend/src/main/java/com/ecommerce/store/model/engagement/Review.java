package com.ecommerce.store.model.engagement;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.ecommerce.store.model.BaseEntity;

@Entity
@Table(name = "reviews")
@Getter
@Setter
@NoArgsConstructor
public class Review extends BaseEntity {

	@Column(updatable = false)
	private Long productId;

	@Column(updatable = false)
	private Long userId;

	private int rating;

	@Column(name = "review_text")
	private String text;

	private Instant createdAt;

	private Instant updatedAt;

}
