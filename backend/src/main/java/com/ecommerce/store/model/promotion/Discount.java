package com.ecommerce.store.model.promotion;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.enums.DiscountType;

/** On exactly one of a product and a category. Applies while active, from validFrom until validTo. */
@Entity
@Table(name = "discounts")
@Getter
@Setter
@NoArgsConstructor
public class Discount extends BaseEntity {

	private Long productId;

	private Long categoryId;

	@Enumerated(EnumType.STRING)
	private DiscountType type;

	private BigDecimal value;

	private Instant validFrom;

	private Instant validTo;

	private boolean active;

	private Long createdBy;

	@CreationTimestamp
	private Instant createdAt;

	@UpdateTimestamp
	private Instant updatedAt;

}
