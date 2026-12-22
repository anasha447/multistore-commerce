package com.ecommerce.store.controller.catalog;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.catalog.ProductRequest;
import com.ecommerce.store.dto.response.catalog.ProductResponse;
import com.ecommerce.store.service.interfaces.catalog.ProductService;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
class ProductController {

	private final ProductService productService;

	@GetMapping
	Page<ProductResponse> list(@RequestParam(required = false) Long categoryId,
			@RequestParam(defaultValue = "false") boolean includeSubcategories,
			@RequestParam(defaultValue = "false") boolean includeInactive, Pageable pageable) {
		return productService.list(categoryId, includeSubcategories, includeInactive, pageable);
	}

	@GetMapping("/{id}")
	ProductResponse get(@PathVariable Long id) {
		return productService.get(id);
	}

	@GetMapping("/slug/{slug}")
	ProductResponse bySlug(@PathVariable String slug) {
		return productService.bySlug(slug);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ProductResponse create(@Valid @RequestBody ProductRequest request) {
		return productService.create(request);
	}

	@PutMapping("/{id}")
	ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
		return productService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		productService.delete(id);
	}

}
