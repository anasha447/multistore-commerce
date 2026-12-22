package com.ecommerce.store.service.interfaces.catalog;

import java.util.List;
import com.ecommerce.store.dto.request.catalog.ProductImageRequest;
import com.ecommerce.store.dto.response.catalog.ProductImageResponse;

/** Images of a product, by display order then age. At most one is primary: a new primary clears the others. */
public interface ProductImageService {

	List<ProductImageResponse> forProduct(Long productId);

	ProductImageResponse add(Long productId, ProductImageRequest request);

	/** Converts and stores the file first, then saves the row: a failed conversion leaves no row. */
	ProductImageResponse upload(Long productId, byte[] file, Long variantId, String altText, int displayOrder, boolean primary);

	ProductImageResponse update(Long imageId, ProductImageRequest request);

	/** Removes the row; the stored file goes after the commit, once nothing uses it. */
	void delete(Long imageId);

}
