package com.ecommerce.store.service.impl.catalog;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.config.cache.AfterCommit;
import com.ecommerce.store.config.cache.ClearsCatalog;
import com.ecommerce.store.dto.request.catalog.ProductImageRequest;
import com.ecommerce.store.dto.response.catalog.ProductImageResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.catalog.ProductImage;
import com.ecommerce.store.model.catalog.ProductVariant;
import com.ecommerce.store.repository.catalog.ProductImageRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.catalog.CatalogReadService;
import com.ecommerce.store.service.interfaces.catalog.MediaService;
import com.ecommerce.store.service.interfaces.catalog.ProductImageService;

/** Reads products and variants directly; stores files through MediaService, never inside a transaction. */
@Service
@RequiredArgsConstructor
class ProductImageServiceImpl implements ProductImageService {

	/** https, at most 2048 characters, no spaces (BUSINESS-RULES, images). */
	private static final Pattern HTTPS = Pattern.compile("https://\\S{1,2040}");

	private final ProductImageRepository images;

	private final ProductRepository products;

	private final ProductVariantRepository variants;

	private final MediaService media;

	private final CatalogReadService reads;

	private final AuditService audit;

	private final TransactionTemplate transaction;

	@Override
	public List<ProductImageResponse> forProduct(Long productId) {
		List<ProductImageResponse> found = reads.images(productId);
		if (found == null) {
			throw ApiException.notFound("Product not found.");
		}
		return found;
	}

	@Override
	@ClearsCatalog
	public ProductImageResponse add(Long productId, ProductImageRequest request) {
		requireAddress(request.url());
		return transaction.execute(status -> save(new ProductImage(), productId, request.variantId(), request.url(),
				request.altText(), request.displayOrder(), request.primary()));
	}

	@Override
	@ClearsCatalog
	public ProductImageResponse upload(Long productId, byte[] file, Long variantId, String altText, int displayOrder,
			boolean primary) {
		// cheap checks first: a doomed request should not cost a decode
		if (altText != null && altText.length() > 255) {
			throw ApiException.badRequest("The alt text can have at most 255 characters.");
		}
		transaction.executeWithoutResult(status -> {
			requireProduct(productId);
			requireVariantOf(productId, variantId);
		});
		String url = media.store(file);
		try {
			return transaction.execute(status -> save(new ProductImage(), productId, variantId, url, altText, displayOrder, primary));
		}
		catch (RuntimeException ex) {
			media.remove(url);
			throw ex;
		}
	}

	@Override
	@ClearsCatalog
	public ProductImageResponse update(Long imageId, ProductImageRequest request) {
		requireAddress(request.url());
		return transaction.execute(status -> {
			ProductImage image = find(imageId);
			String before = image.getUrl();
			ProductImageResponse after = save(image, image.getProductId(), request.variantId(), request.url(), request.altText(),
					request.displayOrder(), request.primary());
			if (!before.equals(after.url())) {
				AfterCommit.run(() -> removeIfUnused(before));
			}
			return after;
		});
	}

	@Override
	@ClearsCatalog
	@Transactional
	public void delete(Long imageId) {
		ProductImage image = find(imageId);
		ProductImageResponse before = ProductImageResponse.from(image);
		images.delete(image);
		audit.record("IMAGE_DELETED", "image", imageId, before, null);
		AfterCommit.run(() -> removeIfUnused(image.getUrl()));
	}

	private ProductImageResponse save(ProductImage image, Long productId, Long variantId, String url, String altText,
			int displayOrder, boolean primary) {
		requireProduct(productId);
		requireVariantOf(productId, variantId);
		images.lockProduct(productId);
		boolean created = image.getId() == null;
		ProductImageResponse before = created ? null : ProductImageResponse.from(image);
		if (primary) {
			images.clearPrimary(productId, created ? 0L : image.getId());
		}
		image.setProductId(productId);
		image.setVariantId(variantId);
		image.setUrl(url);
		image.setAltText(altText);
		image.setDisplayOrder(displayOrder);
		image.setPrimary(primary);
		ProductImage saved = images.saveAndFlush(image);
		ProductImageResponse after = ProductImageResponse.from(saved);
		audit.record(created ? "IMAGE_CREATED" : "IMAGE_UPDATED", "image", saved.getId(), before, after);
		return after;
	}

	/** Outside any transaction: a file used by another image stays. */
	private void removeIfUnused(String url) {
		if (media.isOwn(url) && !images.existsByUrl(url)) {
			media.remove(url);
		}
	}

	private void requireAddress(String url) {
		if (!media.isOwn(url) && !HTTPS.matcher(url).matches()) {
			throw ApiException.badRequest("Image URL must be an upload from this store or an https:// address");
		}
	}

	private void requireProduct(Long productId) {
		if (!products.existsById(productId)) {
			throw ApiException.notFound("Product not found.");
		}
	}

	private void requireVariantOf(Long productId, Long variantId) {
		if (variantId == null) {
			return;
		}
		Long owner = variants.findById(variantId).map(ProductVariant::getProductId).orElse(null);
		if (!Objects.equals(owner, productId)) {
			throw ApiException.badRequest("Variant " + variantId + " does not belong to product " + productId);
		}
	}

	private ProductImage find(Long id) {
		return images.findById(id).orElseThrow(() -> ApiException.notFound("Image not found."));
	}

}
