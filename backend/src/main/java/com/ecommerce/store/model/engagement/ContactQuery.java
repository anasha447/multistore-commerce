package com.ecommerce.store.model.engagement;

import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.ecommerce.store.model.BaseEntity;
import com.ecommerce.store.model.enums.ContactQueryStatus;

@Entity
@Table(name = "contact_queries")
@Getter
@Setter
@NoArgsConstructor
public class ContactQuery extends BaseEntity {

	private String email;

	private String queryType;

	private String message;

	@Enumerated(EnumType.STRING)
	private ContactQueryStatus status;

	private Instant createdAt;

	private Instant updatedAt;

}
