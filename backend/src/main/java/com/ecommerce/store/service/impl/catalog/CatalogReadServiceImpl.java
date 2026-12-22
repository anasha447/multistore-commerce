package com.ecommerce.store.service.impl.catalog;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.response.catalog.CategoryResponse;
import com.ecommerce.store.dto.response.catalog.ProductImageResponse;
import com.ecommerce.store.dto.response.catalog.ProductPage;
import com.ecommerce.store.dto.response.catalog.ProductResponse;
import com.ecommerce.store.dto.response.catalog.ProductVariantResponse;
import com.ecommerce.store.dto.response.catalog.VariantPriceStockResponse;
import com.ecommerce.store.dto.response.promotion.DiscountResponse;
import com.ecommerce.store.model.catalog.Category;
import com.ecommerce.store.model.catalog.Product;
import com.ecommerce.store.model.catalog.ProductVariant;
import com.ecommerce.store.repository.catalog.CategoryRepository;
import com.ecommerce.store.repository.catalog.ProductImageRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.repository.promotion.DiscountRepository;
import com.ecommerce.store.service.interfaces.catalog.CatalogReadService;
import com.ecommerce.store.service.support.Prices;
import com.ecommerce.store.service.support.Pricing;

/** Reads only; the catalog services own the tables and clear these caches after their commits. */
@Service
@RequiredArgsConstructor
class CatalogReadServiceImpl implements CatalogReadService {

	private final CategoryRepository categories;

	private final ProductRepository products;

	private final ProductVariantRepository variants;

	private final ProductImageRepository images;

	private final DiscountRepository discounts;

	private final Clock clock;

	@Override
	@Cacheable(cacheNames = CacheNames.CATEGORY_LISTS, key = "'top'", sync = true)
	@Transactional(readOnly = true)
	public List<CategoryResponse> topCategories() {
		return categories.findActiveTopLevel().stream().map(CategoryResponse::from).toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.CATEGORY_LISTS, key = "'tree'", sync = true)
	@Transactional(readOnly = true)
	public List<CategoryResponse> categoryTree() {
		Map<Long, List<Category>> byParent = new HashMap<>();
		for (Category category : categories.findActive()) {
			byParent.computeIfAbsent(category.getParentId(), parent -> new ArrayList<>()).add(category);
		}
		return branch(byParent, null);
	}

	@Override
	@Cacheable(cacheNames = CacheNames.CATEGORY, key = "#id", sync = true)
	@Transactional(readOnly = true)
	public CategoryResponse category(Long id) {
		return categories.findById(id).map(CategoryResponse::from).orElse(null);
	}

	@Override
	@Cacheable(cacheNames = CacheNames.CATEGORY_LISTS, key = "'children:' + #id", sync = true)
	@Transactional(readOnly = true)
	public List<CategoryResponse> categoryChildren(Long id) {
		if (!categories.existsById(id)) {
			return null;
		}
		return categories.findActiveChildren(id).stream().map(CategoryResponse::from).toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.PRODUCT_PAGES,
			key = "#categoryId + ':' + #includeSubcategories + ':' + #pageable.pageNumber + ':' + #pageable.pageSize + ':' + #pageable.sort",
			sync = true)
	@Transactional(readOnly = true)
	public ProductPage products(Long categoryId, boolean includeSubcategories, Pageable pageable) {
		Page<Product> found;
		if (categoryId == null) {
			found = products.findByActiveTrue(pageable);
		} else if (includeSubcategories) {
			found = products.findByActiveTrueAndCategoryIdIn(categories.findSubtree(categoryId), pageable);
		} else {
			found = products.findByActiveTrueAndCategoryId(categoryId, pageable);
		}
		return new ProductPage(found.map(ProductResponse::from).getContent(), found.getTotalElements());
	}

	@Override
	@Cacheable(cacheNames = CacheNames.PRODUCT, key = "'id:' + #id", sync = true)
	@Transactional(readOnly = true)
	public ProductResponse product(Long id) {
		return products.findById(id).map(ProductResponse::from).orElse(null);
	}

	@Override
	@Cacheable(cacheNames = CacheNames.PRODUCT, key = "'slug:' + #slug", sync = true)
	@Transactional(readOnly = true)
	public ProductResponse productBySlug(String slug) {
		return products.findBySlug(slug).map(ProductResponse::from).orElse(null);
	}

	@Override
	@Cacheable(cacheNames = CacheNames.VARIANTS, key = "#productId", sync = true)
	@Transactional(readOnly = true)
	public List<ProductVariantResponse> variants(Long productId) {
		Product product = products.findById(productId).orElse(null);
		if (product == null) {
			return null;
		}
		List<Pricing.Reduction> discounted = Prices.applying(product, discounts, categories, clock.instant());
		return variants.findByProductIdAndActiveTrueOrderByCreatedAt(productId).stream().map(variant -> {
			BigDecimal list = Prices.list(variant, product);
			return ProductVariantResponse.from(variant, list, Pricing.effective(list, discounted), 0);
		}).toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.VARIANT, key = "#variantId", sync = true)
	@Transactional(readOnly = true)
	public VariantPriceStockResponse variant(Long variantId) {
		ProductVariant variant = variants.findById(variantId).orElse(null);
		Product product = (variant == null) ? null : products.findById(variant.getProductId()).orElse(null);
		if (product == null) {
			return null;
		}
		return new VariantPriceStockResponse(variant.getId(), product.getId(), variant.getSku(), product.getName(),
				Pricing.effective(Prices.list(variant, product), Prices.applying(product, discounts, categories, clock.instant())), 0, product.isActive() && variant.isActive());
	}

	@Override
	@Cacheable(cacheNames = CacheNames.IMAGES, key = "#productId", sync = true)
	@Transactional(readOnly = true)
	public List<ProductImageResponse> images(Long productId) {
		if (!products.existsById(productId)) {
			return null;
		}
		return images.findByProductIdOrderByDisplayOrderAscCreatedAtAsc(productId).stream().map(ProductImageResponse::from).toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.DISCOUNTS, key = "#productId", sync = true)
	@Transactional(readOnly = true)
	public List<DiscountResponse> discountsFor(Long productId) {
		Product product = products.findById(productId).orElse(null);
		if (product == null) {
			return null;
		}
		return discounts.findApplying(productId, categories.findPath(product.getCategoryId()), clock.instant())
			.stream()
			.map(DiscountResponse::from)
			.toList();
	}

	@Override
	@Cacheable(cacheNames = CacheNames.DISCOUNT, key = "#id", sync = true)
	@Transactional(readOnly = true)
	public DiscountResponse discount(Long id) {
		return discounts.findById(id).map(DiscountResponse::from).orElse(null);
	}

	private List<CategoryResponse> branch(Map<Long, List<Category>> byParent, Long parentId) {
		return byParent.getOrDefault(parentId, List.of())
			.stream()
			.map(category -> CategoryResponse.from(category, branch(byParent, category.getId())))
			.toList();
	}

}
