package com.ecommerce.store.service.interfaces.promotion;

import java.util.List;
import com.ecommerce.store.dto.request.promotion.DiscountRequest;
import com.ecommerce.store.dto.response.promotion.DiscountResponse;

/** Owns discounts. */
public interface DiscountService {

	/** Active and inside their dates now, on the product and on every category above it. */
	List<DiscountResponse> forProduct(Long productId);

	/** Also an inactive or past one. */
	DiscountResponse get(Long id);

	DiscountResponse create(DiscountRequest request);

	DiscountResponse update(Long id, DiscountRequest request);

	/** Removes it; the audit entry keeps what it was. */
	void delete(Long id);

}
