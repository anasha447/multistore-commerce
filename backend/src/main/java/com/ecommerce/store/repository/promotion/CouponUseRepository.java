package com.ecommerce.store.repository.promotion;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import com.ecommerce.store.model.BaseEntity;

/** Uses of coupons. Plain SQL: every change is one guarded statement, never a read followed by a write. */
@Repository
@RequiredArgsConstructor
public class CouponUseRepository {

	private final JdbcClient jdbc;

	/** Uses by this customer that were not given back. */
	public int countOpen(Long couponId, String customerKey) {
		return jdbc.sql("select count(*) from coupon_redemptions where coupon_id = ? and customer_key = ? and returned_at is null")
			.params(couponId, customerKey)
			.query(Integer.class)
			.single();
	}

	/** One more use, unless that would pass max_uses. */
	public boolean claim(Long couponId) {
		return jdbc.sql("""
				update coupons set used_count = used_count + 1, updated_at = now()
				 where id = ? and (max_uses is null or used_count < max_uses)""")
			.params(couponId)
			.update() == 1;
	}

	public void addRedemption(Long couponId, String customerKey, String orderNumber) {
		jdbc.sql("insert into coupon_redemptions (id, coupon_id, customer_key, order_number) values (?, ?, ?, ?)")
			.params(BaseEntity.newId(), couponId, customerKey, orderNumber)
			.update();
	}

	/** Marks the order's use as given back; empty when there was none, or it was given back already. */
	public Optional<Long> giveBack(String orderNumber) {
		return jdbc.sql("""
				update coupon_redemptions set returned_at = now()
				 where order_number = ? and returned_at is null
				returning coupon_id""")
			.params(orderNumber)
			.query(Long.class)
			.optional();
	}

	public void release(Long couponId) {
		jdbc.sql("update coupons set used_count = used_count - 1, updated_at = now() where id = ? and used_count > 0")
			.params(couponId)
			.update();
	}

}
