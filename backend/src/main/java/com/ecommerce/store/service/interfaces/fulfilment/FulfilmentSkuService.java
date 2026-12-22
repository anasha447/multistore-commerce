package com.ecommerce.store.service.interfaces.fulfilment;

import com.ecommerce.store.dto.request.fulfilment.FulfilmentSkuRequest;
import com.ecommerce.store.dto.response.fulfilment.FulfilmentProductResponse;
import com.ecommerce.store.dto.response.fulfilment.FulfilmentVariantResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Which variants Qikink makes, edited in the adventure console (ADR-0024). Where Qikink is off, as in Matessa, every
 * call answers 404.
 */
public interface FulfilmentSkuService {

	/** Products, newest first unless sorted by name, with how many of their active variants are linked. */
	Page<FulfilmentProductResponse> products(Boolean complete, String search, Pageable pageable);

	/** The product's active variants with both SKUs. */
	List<FulfilmentVariantResponse> variants(Long productId);

	/** Links the variant to a Qikink SKU, or changes the link. Audited. */
	FulfilmentVariantResponse link(Long variantId, FulfilmentSkuRequest request);

	/** We ship the variant ourselves from now on. Audited when there was a link. */
	void unlink(Long variantId);

	/**
	 * Copies the links still written in {@code QIKINK_SKUS} into the table, once: only while the table is empty, so a
	 * link removed in the console stays removed. Pairs whose SKU no variant has are logged and skipped.
	 */
	void importFromSettings();

}
