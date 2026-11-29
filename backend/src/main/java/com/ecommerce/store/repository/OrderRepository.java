package com.ecommerce.store.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

	boolean existsByOrderNumber(String orderNumber);

	/** For the rest of this transaction: wait at most 3 s for a lock, then give up (CHECKOUT-AND-ORDERS). */
	@Query(nativeQuery = true, value = "select set_config('lock_timeout', '3s', true)")
	String limitLockWaits();

}
