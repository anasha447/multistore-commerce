package com.ecommerce.store.service.impl;

import com.ecommerce.store.config.Qikink;
import com.ecommerce.store.config.QikinkProperties;
import com.ecommerce.store.model.ProductVariant;
import com.ecommerce.store.repository.FulfilmentSkuRepository;
import com.ecommerce.store.repository.FulfilmentSkuRepository.Link;
import com.ecommerce.store.repository.ProductVariantRepository;
import com.ecommerce.store.service.interfaces.FulfilmentSkuService;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Owns {@code fulfilment_skus} (ADR-0024). Loaded in every store; with Qikink off it does nothing. */
@Service
@RequiredArgsConstructor
@Slf4j
class FulfilmentSkuServiceImpl implements FulfilmentSkuService {

	private final FulfilmentSkuRepository links;

	private final ProductVariantRepository variants;

	private final QikinkProperties settings;

	private final Clock clock;

	@Override
	@Transactional
	public void importFromSettings() {
		if (!settings.enabled()) {
			return;
		}
		Map<String, String> pairs = settings.skuMap();
		if (pairs.isEmpty() || links.existsAny()) {
			return;
		}
		int copied = 0;
		List<String> unknown = new ArrayList<>();
		for (Map.Entry<String, String> pair : pairs.entrySet()) {
			Optional<ProductVariant> variant = variants.findBySku(pair.getKey());
			if (variant.isEmpty()) {
				unknown.add(pair.getKey());
				continue;
			}
			links.link(variant.get().getId(), FulfilmentServiceImpl.PROVIDER, parse(pair.getValue()), clock.instant());
			copied++;
		}
		log.info("Copied {} Qikink links from QIKINK_SKUS; edit them in the console and remove the line from the env", copied);
		if (!unknown.isEmpty()) {
			log.warn("QIKINK_SKUS names SKUs no variant has, not copied: {}", String.join(", ", unknown));
		}
	}

	/** {@code plain:MRnHs-Bk-L} is a catalogue item sent unprinted, as ADR-0020 wrote it. */
	private static Link parse(String mapped) {
		boolean plain = mapped.startsWith(Qikink.Line.PLAIN);
		return new Link(plain ? mapped.substring(Qikink.Line.PLAIN.length()).strip() : mapped, plain);
	}

}
