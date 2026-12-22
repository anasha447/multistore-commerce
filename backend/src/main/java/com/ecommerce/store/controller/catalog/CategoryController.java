package com.ecommerce.store.controller.catalog;

import java.util.List;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.catalog.CategoryRequest;
import com.ecommerce.store.dto.response.catalog.CategoryResponse;
import com.ecommerce.store.service.interfaces.catalog.CategoryService;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
class CategoryController {

	private final CategoryService categoryService;

	@GetMapping
	List<CategoryResponse> topLevel() {
		return categoryService.topLevel();
	}

	@GetMapping("/tree")
	List<CategoryResponse> tree() {
		return categoryService.tree();
	}

	@GetMapping("/{id}")
	CategoryResponse get(@PathVariable Long id) {
		return categoryService.get(id);
	}

	@GetMapping("/{id}/children")
	List<CategoryResponse> children(@PathVariable Long id) {
		return categoryService.children(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
		return categoryService.create(request);
	}

	@PutMapping("/{id}")
	CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
		return categoryService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		categoryService.delete(id);
	}

}
