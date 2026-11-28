package com.ecommerce.store.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ecommerce.store.dto.request.CategoryRequest;
import com.ecommerce.store.dto.response.CategoryResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.Category;
import com.ecommerce.store.repository.CategoryRepository;
import com.ecommerce.store.service.interfaces.AuditService;
import com.ecommerce.store.service.interfaces.CategoryService;

@Service
@RequiredArgsConstructor
class CategoryServiceImpl implements CategoryService {

	private final CategoryRepository categories;

	private final AuditService audit;

	private final TransactionTemplate transaction;

	@Override
	@Transactional(readOnly = true)
	public List<CategoryResponse> topLevel() {
		return categories.findActiveTopLevel().stream().map(CategoryResponse::from).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryResponse> tree() {
		Map<Long, List<Category>> byParent = new HashMap<>();
		for (Category category : categories.findActive()) {
			byParent.computeIfAbsent(category.getParentId(), parent -> new ArrayList<>()).add(category);
		}
		return branch(byParent, null);
	}

	@Override
	@Transactional(readOnly = true)
	public CategoryResponse get(Long id) {
		return CategoryResponse.from(find(id));
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryResponse> children(Long id) {
		find(id);
		return categories.findActiveChildren(id).stream().map(CategoryResponse::from).toList();
	}

	@Override
	public CategoryResponse create(CategoryRequest request) {
		return save(null, request);
	}

	@Override
	public CategoryResponse update(Long id, CategoryRequest request) {
		return save(id, request);
	}

	@Override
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

	private List<CategoryResponse> branch(Map<Long, List<Category>> byParent, Long parentId) {
		return byParent.getOrDefault(parentId, List.of())
			.stream()
			.map(category -> CategoryResponse.from(category, branch(byParent, category.getId())))
			.toList();
	}

	private Category find(Long id) {
		return categories.findById(id).orElseThrow(() -> ApiException.notFound("Category not found."));
	}

	private static ApiException slugTaken(String slug) {
		return ApiException.conflict("Category slug already exists: " + slug);
	}

}
