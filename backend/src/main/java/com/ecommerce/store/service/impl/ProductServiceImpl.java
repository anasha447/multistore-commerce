package com.ecommerce.store.service.impl;

import java.math.RoundingMode;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.dto.request.ProductRequest;
import com.ecommerce.store.dto.response.ProductResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.Product;
import com.ecommerce.store.repository.ProductRepository;
import com.ecommerce.store.service.Paging;
import com.ecommerce.store.service.interfaces.AuditService;
import com.ecommerce.store.service.interfaces.CategoryService;
import com.ecommerce.store.service.interfaces.ProductService;
import com.ecommerce.store.service.interfaces.VariantService;

@Service
@RequiredArgsConstructor
class ProductServiceImpl implements ProductService {

	/** New products first, so the home page shows them (owner's decision, 29 November 2026). */
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

	private final ProductRepository products;

	private final CategoryService categoryService;

	private final VariantService variantService;

	private final AuditService audit;

	private final TransactionTemplate transaction;

	@Override
	@Transactional(readOnly = true)
	public Page<ProductResponse> list(Long categoryId, Pageable pageable) {
		Pageable page = Paging.sorted(pageable, NEWEST_FIRST, "createdAt", "name", "basePrice");
		Page<Product> found = (categoryId == null) ? products.findByActiveTrue(page)
				: products.findByActiveTrueAndCategoryId(categoryId, page);
		return found.map(ProductResponse::from);
	}

	@Override
	@Transactional(readOnly = true)
	public ProductResponse get(Long id) {
		return ProductResponse.from(find(id));
	}

	@Override
	@Transactional(readOnly = true)
	public ProductResponse bySlug(String slug) {
		return ProductResponse.from(products.findBySlug(slug).orElseThrow(ProductServiceImpl::notFound));
	}

	@Override
	public ProductResponse create(ProductRequest request) {
		return save(null, request);
	}

	@Override
	public ProductResponse update(Long id, ProductRequest request) {
		return save(id, request);
	}

	@Override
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
