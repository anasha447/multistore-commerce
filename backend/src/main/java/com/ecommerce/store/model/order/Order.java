package com.ecommerce.store.model.order;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.enums.OrderStatus;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.model.enums.PaymentStatus;
import com.ecommerce.store.model.enums.ShippingStatus;

/** Exactly one of userId and guestEmail. Two edits at the same moment: the second fails on the version. */
@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order extends BaseEntity {

	@Column(updatable = false)
	private String orderNumber;

	@Column(updatable = false)
	private Long userId;

	@Column(updatable = false)
	private String guestEmail;

	@Enumerated(EnumType.STRING)
	private OrderStatus status;

	private BigDecimal subtotal;

	private BigDecimal discountAmount;

	private BigDecimal total;

	private String couponCode;

	/** The address as JSON, as it was at checkout. */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "shipping_address_snapshot")
	private String shippingAddress;

	private String shippingState;

	@Enumerated(EnumType.STRING)
	private PaymentStatus paymentStatus;

	@Enumerated(EnumType.STRING)
	private PaymentMethod paymentMethod;

	private String transactionId;

	@Enumerated(EnumType.STRING)
	private ShippingStatus shippingStatus;

	private String shippingMethod;

	private String trackingNumber;

	private Instant holdExpiresAt;

	@Version
	private long version;

	private Instant createdAt;

	private Instant updatedAt;

}
