package com.ecommerce.store.service.interfaces.catalog;

import java.util.List;
import org.springframework.data.domain.Pageable;
import com.ecommerce.store.dto.response.catalog.CategoryResponse;
import com.ecommerce.store.dto.response.catalog.ProductImageResponse;
import com.ecommerce.store.dto.response.catalog.ProductPage;
import com.ecommerce.store.dto.response.catalog.ProductResponse;
import com.ecommerce.store.dto.response.catalog.ProductVariantResponse;
import com.ecommerce.store.dto.response.catalog.VariantPriceStockResponse;
import com.ecommerce.store.dto.response.promotion.DiscountResponse;

/**
 * Every public catalog read, answered from Redis when it can be (CACHING.md). Something that does not exist is
 * null, and null is remembered too, so scanning unknown ids costs no database work. The services turn null into
 * 404. Variant answers carry stock 0: stock is cached apart and added by VariantService.
 */
public interface CatalogReadService {

	List<CategoryResponse> topCategories();

	List<CategoryResponse> categoryTree();

	CategoryResponse category(Long id);

	/** Null when the category does not exist. */
	List<CategoryResponse> categoryChildren(Long id);

	/** The pageable is already checked: sort fields are known. */
	/** Active products of one category, or of it and the active categories below it, or of all. */
	ProductPage products(Long categoryId, boolean includeSubcategories, Pageable pageable);

	ProductResponse product(Long id);

	ProductResponse productBySlug(String slug);

	/** Null when the product does not exist. */
	List<ProductVariantResponse> variants(Long productId);

	VariantPriceStockResponse variant(Long variantId);

	/** Null when the product does not exist. */
	List<ProductImageResponse> images(Long productId);

	/** Applying now to the product and the categories above it. Null when the product does not exist. */
	List<DiscountResponse> discountsFor(Long productId);

	DiscountResponse discount(Long id);

}
