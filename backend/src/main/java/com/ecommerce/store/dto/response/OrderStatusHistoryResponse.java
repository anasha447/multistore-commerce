package com.ecommerce.store.dto.response;

import java.time.Instant;
import com.ecommerce.store.model.OrderStatusHistory;
import com.ecommerce.store.model.enums.OrderStatus;

/** fromStatus is null for the first row: the order was placed. */
public record OrderStatusHistoryResponse(Long id, OrderStatus fromStatus, OrderStatus toStatus, String note, Long changedBy,
		Instant changedAt) {

	public static OrderStatusHistoryResponse from(OrderStatusHistory move) {
		return new OrderStatusHistoryResponse(move.getId(), move.getFromStatus(), move.getToStatus(), move.getNote(),
				move.getChangedBy(), move.getChangedAt());
	}

}
