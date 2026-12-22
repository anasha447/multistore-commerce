package com.ecommerce.store.dto.response.order;

import java.math.BigDecimal;
import com.ecommerce.store.model.order.OrderItem;

public record OrderItemResponse(Long id, Long productVariantId, String productName, String sku, BigDecimal unitPrice, int quantity,
		BigDecimal lineTotal) {

	public static OrderItemResponse from(OrderItem item) {
		return new OrderItemResponse(item.getId(), item.getVariantId(), item.getProductName(), item.getSku(), item.getUnitPrice(),
				item.getQuantity(), item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
	}

}
