package com.ecommerce.store.service.impl;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.enums.StockReason;
import com.ecommerce.store.repository.StockRepository;
import com.ecommerce.store.security.Caller;
import com.ecommerce.store.service.interfaces.InventoryService;

@Service
@RequiredArgsConstructor
class InventoryServiceImpl implements InventoryService {

	private final StockRepository stock;

	private final Caller caller;

	@Override
	@Transactional(readOnly = true)
	public Map<Long, Integer> levels(Collection<Long> variantIds) {
		return stock.findLevels(variantIds);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void take(String reference, Map<Long, Integer> quantities) {
		Map<Long, Integer> sorted = checked(reference, quantities);
		stock.lock(sorted.keySet());
		sorted.forEach((variantId, quantity) -> {
			if (!stock.existsMovement(reference, variantId, StockReason.SALE)) {
				int after = stock.change(variantId, -quantity).orElseThrow(() -> ApiException.conflict("Not enough stock."));
				stock.addMovement(variantId, -quantity, after, StockReason.SALE, reference, caller.id().orElse(null));
			}
		});
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void putBack(String reference, Map<Long, Integer> quantities) {
		Map<Long, Integer> sorted = checked(reference, quantities);
		stock.lock(sorted.keySet());
		sorted.forEach((variantId, quantity) -> {
			boolean taken = stock.existsMovement(reference, variantId, StockReason.SALE);
			if (taken && !stock.existsMovement(reference, variantId, StockReason.RETURN)) {
				int after = stock.change(variantId, quantity).orElseThrow();
				stock.addMovement(variantId, quantity, after, StockReason.RETURN, reference, caller.id().orElse(null));
			}
		});
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void setLevel(Long variantId, int quantity) {
		Assert.isTrue(quantity >= 0, "a level is never negative");
		Integer before = stock.set(variantId, quantity).orElse(null);
		if (before == null) {
			stock.addLevel(variantId, quantity);
			before = 0;
		}
		if (quantity != before) {
			stock.addMovement(variantId, quantity - before, quantity, StockReason.ADJUSTMENT, null, caller.id().orElse(null));
		}
	}

	/** In ascending variant order: every transaction locks in the same order. */
	private static Map<Long, Integer> checked(String reference, Map<Long, Integer> quantities) {
		Assert.hasText(reference, "a sale needs a reference");
		quantities.values().forEach(quantity -> Assert.isTrue(quantity > 0, "quantities are positive"));
		return new TreeMap<>(quantities);
	}

}
