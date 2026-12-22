package com.ecommerce.store.service.interfaces.catalog;

import java.util.List;
import com.ecommerce.store.dto.request.catalog.ProductVariantRequest;
import com.ecommerce.store.dto.response.catalog.ProductVariantResponse;
import com.ecommerce.store.dto.response.catalog.VariantPriceStockResponse;
import com.ecommerce.store.model.catalog.Product;

/** Variants and their SKUs. Every product has a default variant; it carries the stock while the product has no others. */
public interface VariantService {

	/** Active variants, the default one included while active, in creation order. */
	List<ProductVariantResponse> forProduct(Long productId);

	VariantPriceStockResponse priceAndStock(Long variantId);

	/** Generated SKU; the default variant steps aside while real variants exist. */
	ProductVariantResponse create(Long productId, ProductVariantRequest request);

	/** The SKU never changes; the default variant keeps no size or colour. Saving makes it active again. */
	ProductVariantResponse update(Long id, ProductVariantRequest request);

	/** Makes it inactive. The default variant cannot be removed; removing the last real one brings it back with stock 0. */
	void delete(Long id);

	/** Inside the caller's transaction, for a new product. */
	void createDefault(Product product, int stock);

}
