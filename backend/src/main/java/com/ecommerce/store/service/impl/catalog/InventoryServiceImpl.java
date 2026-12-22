package com.ecommerce.store.service.impl.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.enums.StockReason;
import com.ecommerce.store.repository.catalog.StockRepository;
import com.ecommerce.store.security.request.Caller;
import com.ecommerce.store.service.event.StockLow;
import com.ecommerce.store.service.interfaces.catalog.InventoryService;

@Slf4j
@Service
@RequiredArgsConstructor
class InventoryServiceImpl implements InventoryService {

	private final StockRepository stock;

	private final Caller caller;

	private final CacheManager caches;

	private final ApplicationEventPublisher events;

	@Override
	@Transactional(readOnly = true)
	@Scheduled(cron = "0 30 3 * * *", zone = "Asia/Kolkata")
	public List<Long> checkLedger() {
		List<Long> wrong = stock.findLedgerMismatches();
		wrong.forEach(variantId -> log.error("Stock ledger mismatch: the level of variant {} is not the sum of its movements", variantId));
		if (wrong.isEmpty()) {
			log.info("Stock ledger checked: every level is the sum of its movements");
		}
		return wrong;
	}

	@Override
	@Transactional(readOnly = true)
	public Map<Long, Integer> levels(Collection<Long> variantIds) {
		return stock.findLevels(variantIds);
	}

	@Override
	@Cacheable(cacheNames = CacheNames.STOCK, key = "#variantId", sync = true)
	@Transactional(readOnly = true)
	public Integer level(Long variantId) {
		return stock.findLevels(List.of(variantId)).get(variantId);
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
				forget(variantId);
				if (stock.findRestockLevel(variantId).filter(level -> after <= level).isPresent()) {
					events.publishEvent(new StockLow(variantId));
				}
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
				forget(variantId);
			}
		});
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.STOCK, key = "#variantId")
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

	/** The cache is transaction aware: the entry goes after the commit, never before. */
	private void forget(Long variantId) {
		Objects.requireNonNull(caches.getCache(CacheNames.STOCK)).evict(variantId);
	}

	/** In ascending variant order: every transaction locks in the same order. */
	private static Map<Long, Integer> checked(String reference, Map<Long, Integer> quantities) {
		Assert.hasText(reference, "a sale needs a reference");
		quantities.values().forEach(quantity -> Assert.isTrue(quantity > 0, "quantities are positive"));
		return new TreeMap<>(quantities);
	}

}
