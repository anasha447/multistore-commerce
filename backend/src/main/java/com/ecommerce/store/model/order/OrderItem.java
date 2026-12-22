package com.ecommerce.store.model.order;

import java.math.BigDecimal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.ecommerce.store.model.BaseEntity;

/** A line as it was sold: name, SKU and price are copies, so later catalog edits never change an order. */
@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
public class OrderItem extends BaseEntity {

	private Long orderId;

	private int lineNo;

	private Long variantId;

	@Column(name = "product_name_snapshot")
	private String productName;

	@Column(name = "sku_snapshot")
	private String sku;

	@Column(name = "unit_price_snapshot")
	private BigDecimal unitPrice;

	private int quantity;

}
