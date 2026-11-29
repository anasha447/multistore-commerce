package com.ecommerce.store.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.ecommerce.store.model.ContactQuery;

public interface ContactQueryRepository extends JpaRepository<ContactQuery, Long> {

}
