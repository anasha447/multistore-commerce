package com.ecommerce.store.service.impl.catalog;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.config.cache.ClearsCatalog;
import com.ecommerce.store.dto.request.catalog.CategoryRequest;
import com.ecommerce.store.dto.response.catalog.CategoryResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.catalog.Category;
import com.ecommerce.store.repository.catalog.CategoryRepository;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.interfaces.catalog.CatalogReadService;
import com.ecommerce.store.service.interfaces.catalog.CategoryService;

@Service
@RequiredArgsConstructor
class CategoryServiceImpl implements CategoryService {

	private final CategoryRepository categories;

	private final CatalogReadService reads;

	private final AuditService audit;

	private final TransactionTemplate transaction;

	@Override
	public List<CategoryResponse> topLevel() {
		return reads.topCategories();
	}

	@Override
	public List<CategoryResponse> tree() {
		return reads.categoryTree();
	}

	@Override
	public CategoryResponse get(Long id) {
		return Optional.ofNullable(reads.category(id)).orElseThrow(CategoryServiceImpl::notFound);
	}

	@Override
	public List<CategoryResponse> children(Long id) {
		return Optional.ofNullable(reads.categoryChildren(id)).orElseThrow(CategoryServiceImpl::notFound);
	}

	@Override
	@ClearsCatalog
	public CategoryResponse create(CategoryRequest request) {
		return save(null, request);
	}

	@Override
	@ClearsCatalog
	public CategoryResponse update(Long id, CategoryRequest request) {
		return save(id, request);
	}

	@Override
	@ClearsCatalog
	@Transactional
	public void delete(Long id) {
		Category category = find(id);
		CategoryResponse before = CategoryResponse.from(category);
		category.setActive(false);
		audit.record("CATEGORY_DELETED", "category", id, before, CategoryResponse.from(category));
	}

	@Override
	@Transactional(readOnly = true)
	public boolean exists(Long id) {
		return id != null && categories.existsById(id);
	}

	/** A slug taken at the same moment by another request still answers 409, not a database error. */
	private CategoryResponse save(Long id, CategoryRequest request) {
		try {
			return transaction.execute(status -> {
				categories.lockTree();
				Category category = (id == null) ? new Category() : find(id);
				CategoryResponse before = (id == null) ? null : CategoryResponse.from(category);
				checkSlug(id, request.slug());
				checkParent(id, request.parentId());
				category.setParentId(request.parentId());
				category.setName(request.name());
				category.setSlug(request.slug());
				category.setDescription(request.description());
				category.setImageUrl(request.imageUrl());
				category.setDisplayOrder(request.displayOrder());
				category.setActive(true);
				Category saved = categories.saveAndFlush(category);
				CategoryResponse after = CategoryResponse.from(saved);
				audit.record((id == null) ? "CATEGORY_CREATED" : "CATEGORY_UPDATED", "category", saved.getId(), before, after);
				return after;
			});
		}
		catch (DataIntegrityViolationException ex) {
			throw categories.existsBySlug(request.slug()) ? slugTaken(request.slug()) : ex;
		}
	}

	private void checkSlug(Long id, String slug) {
		boolean taken = (id == null) ? categories.existsBySlug(slug) : categories.existsBySlugAndIdNot(slug, id);
		if (taken) {
			throw slugTaken(slug);
		}
	}

	/** The parent must exist and must not be the category itself or one of its descendants. */
	private void checkParent(Long id, Long parentId) {
		if (parentId == null) {
			return;
		}
		if (parentId.equals(id)) {
			throw ApiException.badRequest("A category cannot be its own parent");
		}
		if (!categories.existsById(parentId)) {
			throw ApiException.badRequest("Parent category not found: " + parentId);
		}
		for (Long above = parentId; above != null; above = categories.findParentId(above)) {
			if (Objects.equals(above, id)) {
				throw ApiException.badRequest("A category cannot be placed under one of its own subcategories");
			}
		}
	}

	private Category find(Long id) {
		return categories.findById(id).orElseThrow(CategoryServiceImpl::notFound);
	}

	private static ApiException notFound() {
		return ApiException.notFound("Category not found.");
	}

	private static ApiException slugTaken(String slug) {
		return ApiException.conflict("Category slug already exists: " + slug);
	}

}
