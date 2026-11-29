package com.ecommerce.store.model;

import java.time.Instant;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "subscribers")
@Getter
@Setter
@NoArgsConstructor
public class Subscriber extends BaseEntity {

	private String email;

	private String couponCode;

	private String source;

	private Instant createdAt;

}
