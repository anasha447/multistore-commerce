package com.ecommerce.store.model.promotion;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.Column;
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

/** usedCount changes only through the guarded claim and give-back statements, never through a staff edit. */
@Entity
@Table(name = "coupons")
@Getter
@Setter
@NoArgsConstructor
public class Coupon extends BaseEntity {

	private String code;

	@Enumerated(EnumType.STRING)
	private DiscountType discountType;

	private BigDecimal discountValue;

	private BigDecimal minSpend;

	private Integer maxUses;

	@Column(updatable = false)
	private int usedCount;

	private Integer perUserLimit;

	private Instant validFrom;

	private Instant validUntil;

	private boolean active;

	@CreationTimestamp
	private Instant createdAt;

	@UpdateTimestamp
	private Instant updatedAt;

}
