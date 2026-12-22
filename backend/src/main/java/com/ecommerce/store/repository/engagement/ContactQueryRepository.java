package com.ecommerce.store.repository.engagement;

import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.engagement.ContactQuery;

public interface ContactQueryRepository extends JpaRepository<ContactQuery, Long> {

}
