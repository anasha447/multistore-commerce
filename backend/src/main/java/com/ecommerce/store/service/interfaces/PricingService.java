package com.ecommerce.store.service.interfaces;

import java.util.List;
import com.ecommerce.store.service.Pricing;

/**
 * Prices a whole basket from Postgres, never from Redis, in the same few statements whatever its size. Inside a
 * transaction (checkout) it reads that transaction's rows.
 */
public interface PricingService {

	/** Lines are merged and checked first (400 over the limits). Unknown variants come back as unavailable lines. */
	Pricing.Quote quote(List<Pricing.Line> lines);

}
