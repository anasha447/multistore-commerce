package com.ecommerce.store.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.OrderStatusHistory;

/** Append-only: the app role may add rows, never change them. */
public interface OrderHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {

	List<OrderStatusHistory> findByOrderIdOrderByChangedAt(Long orderId);

}
