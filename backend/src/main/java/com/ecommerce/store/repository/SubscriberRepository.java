package com.ecommerce.store.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.Subscriber;

public interface SubscriberRepository extends JpaRepository<Subscriber, Long> {

	boolean existsByEmailIgnoreCase(String email);

}
