package com.ecommerce.store.model.order;

import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Immutable;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.enums.OrderStatus;

/** Every move of an order, never changed: the app role may only add rows. fromStatus is null when placed. */
@Entity
@Immutable
@Table(name = "order_status_history")
@Getter
@Setter
@NoArgsConstructor
public class OrderStatusHistory extends BaseEntity {

	private Long orderId;

	@Enumerated(EnumType.STRING)
	private OrderStatus fromStatus;

	@Enumerated(EnumType.STRING)
	private OrderStatus toStatus;

	private String note;

	private Long changedBy;

	private Instant changedAt;

}
