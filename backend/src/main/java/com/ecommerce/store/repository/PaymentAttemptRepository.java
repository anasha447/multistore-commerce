package com.ecommerce.store.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.PaymentAttempt;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {

	List<PaymentAttempt> findByOrderId(Long orderId);

}
