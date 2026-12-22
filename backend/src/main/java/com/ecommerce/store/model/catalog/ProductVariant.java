package com.ecommerce.store.model.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.ecommerce.store.model.BaseEntity;

/** A sellable form of a product. Every product has a default variant: its own stock while it has no others. */
@Entity
@Table(name = "product_variants")
@Getter
@Setter
@NoArgsConstructor
public class ProductVariant extends BaseEntity {

	private Long productId;

	@Column(updatable = false)
	private String sku;

	private String size;

	private String color;

	/** Shown when a customer picks this variant; the default variant has none (ADR-0022). */
	private String description;

	private BigDecimal priceOverride;

	private Integer restockLevel;

	private boolean active = true;

	@Column(name = "is_default", updatable = false)
	private boolean defaultVariant;

	@Version
	private long version;

	@CreationTimestamp
	private Instant createdAt;

	@UpdateTimestamp
	private Instant updatedAt;

}
