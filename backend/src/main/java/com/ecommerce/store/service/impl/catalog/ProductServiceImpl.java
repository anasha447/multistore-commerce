package com.ecommerce.store.service.impl.catalog;

import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.config.cache.ClearsCatalog;
import com.ecommerce.store.dto.request.catalog.ProductRequest;
import com.ecommerce.store.dto.response.catalog.ProductPage;
import com.ecommerce.store.dto.response.catalog.ProductResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.catalog.Product;
import com.ecommerce.store.repository.catalog.CategoryRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.security.request.Caller;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.catalog.CatalogReadService;
import com.ecommerce.store.service.interfaces.catalog.CategoryService;
import com.ecommerce.store.service.interfaces.catalog.ProductService;
import com.ecommerce.store.service.interfaces.catalog.VariantService;
import com.ecommerce.store.service.support.Paging;

@Service
@RequiredArgsConstructor
class ProductServiceImpl implements ProductService {

	/** New products first, so the home page shows them (owner's decision, 29 November 2026). */
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

	private final ProductRepository products;

	private final CategoryService categoryService;

	private final CategoryRepository categories;

	private final CatalogReadService reads;

	private final VariantService variantService;

	private final AuditService audit;

	private final TransactionTemplate transaction;

	private final Caller caller;

	@Override
	public Page<ProductResponse> list(Long categoryId, boolean includeSubcategories, boolean includeInactive, Pageable pageable) {
		Pageable page = Paging.sorted(pageable, NEWEST_FIRST, "createdAt", "name", "basePrice");
		if (includeInactive && caller.isStaff()) {
			// the console's list: inactive products stay in it with their status; never cached
			Page<Product> found;
			if (categoryId == null) {
				found = products.findAll(page);
			} else if (includeSubcategories) {
				found = products.findByCategoryIdIn(categories.findSubtree(categoryId), page);
			} else {
				found = products.findByCategoryId(categoryId, page);
			}
			return found.map(ProductResponse::from);
		}
		ProductPage found = reads.products(categoryId, includeSubcategories, page);
		return new PageImpl<>(found.content(), page, found.totalElements());
	}

	@Override
	public ProductResponse get(Long id) {
		return Optional.ofNullable(reads.product(id)).orElseThrow(ProductServiceImpl::notFound);
	}

	@Override
	public ProductResponse bySlug(String slug) {
		return Optional.ofNullable(reads.productBySlug(slug)).orElseThrow(ProductServiceImpl::notFound);
	}

	@Override
	@ClearsCatalog
	public ProductResponse create(ProductRequest request) {
		return save(null, request);
	}

	@Override
	@ClearsCatalog
	public ProductResponse update(Long id, ProductRequest request) {
		return save(id, request);
	}

	@Override
	@ClearsCatalog
	@Transactional
	public void delete(Long id) {
		Product product = find(id);
		ProductResponse before = ProductResponse.from(product);
		product.setActive(false);
		audit.record("PRODUCT_DELETED", "product", id, before, ProductResponse.from(product));
	}

	private ProductResponse save(Long id, ProductRequest request) {
		try {
			return transaction.execute(status -> {
				Product product = (id == null) ? new Product() : find(id);
				ProductResponse before = (id == null) ? null : ProductResponse.from(product);
				if (!categoryService.exists(request.categoryId())) {
					throw ApiException.badRequest("Category not found: " + request.categoryId());
				}
				boolean taken = (id == null) ? products.existsBySlug(request.slug())
						: products.existsBySlugAndIdNot(request.slug(), id);
				if (taken) {
					throw slugTaken(request.slug());
				}
				product.setCategoryId(request.categoryId());
				product.setName(request.name());
				product.setSlug(request.slug());
				product.setDescription(request.description());
				product.setBasePrice(request.basePrice().setScale(2, RoundingMode.HALF_UP));
				product.setBrand(request.brand());
				product.setActive(true);
				Product saved = products.saveAndFlush(product);
				if (id == null) {
					variantService.createDefault(saved, Objects.requireNonNullElse(request.stockQuantity(), 0));
				}
				ProductResponse after = ProductResponse.from(saved);
				audit.record((id == null) ? "PRODUCT_CREATED" : "PRODUCT_UPDATED", "product", saved.getId(), before, after);
				return after;
			});
		}
		catch (DataIntegrityViolationException ex) {
			throw products.existsBySlug(request.slug()) ? slugTaken(request.slug()) : ex;
		}
	}

	private Product find(Long id) {
		return products.findById(id).orElseThrow(ProductServiceImpl::notFound);
	}

	private static ApiException notFound() {
		return ApiException.notFound("Product not found.");
	}

	private static ApiException slugTaken(String slug) {
		return ApiException.conflict("Product slug already exists: " + slug);
	}

}
