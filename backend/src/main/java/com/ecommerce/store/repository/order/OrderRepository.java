package com.ecommerce.store.repository.order;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.ecommerce.store.model.order.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

	boolean existsByOrderNumber(String orderNumber);

	/** The order with this number placed with this email: a guest's own email, or the email of the account it belongs to. */
	@Query("select o from Order o where o.orderNumber = :number and (o.guestEmail = :email"
			+ " or o.userId in (select u.id from User u where u.email = :email))")
	Optional<Order> findTracked(String number, String email);

	Optional<Order> findByOrderNumber(String orderNumber);

	Page<Order> findByUserId(Long userId, Pageable pageable);

	/** Unpaid orders whose hold has passed, the longest overdue first (ADR-0021). */
	@Query("select o.id from Order o where o.status = com.ecommerce.store.model.enums.OrderStatus.PENDING"
			+ " and o.holdExpiresAt < :now order by o.holdExpiresAt")
	List<Long> findPastHold(Instant now, Limit limit);

	/** For the rest of this transaction: wait at most 3 s for a lock, then give up (CHECKOUT-AND-ORDERS). */
	@Query(nativeQuery = true, value = "select set_config('lock_timeout', '3s', true)")
	String limitLockWaits();

}
