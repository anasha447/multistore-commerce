package com.ecommerce.store.repository.order;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.order.OrderItem;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

	List<OrderItem> findByOrderIdOrderByLineNo(Long orderId);

}
