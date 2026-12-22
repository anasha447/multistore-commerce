package com.ecommerce.store.repository.engagement;

import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.engagement.Subscriber;

public interface SubscriberRepository extends JpaRepository<Subscriber, Long> {

	boolean existsByEmailIgnoreCase(String email);

}
