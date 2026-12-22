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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.request.catalog.ProductVariantRequest;
import com.ecommerce.store.dto.response.catalog.ProductVariantResponse;
import com.ecommerce.store.dto.response.catalog.VariantPriceStockResponse;
import com.ecommerce.store.service.interfaces.catalog.VariantService;

@RestController
@RequiredArgsConstructor
class VariantController {

	private final VariantService variantService;

	@GetMapping("/api/products/{productId}/variants")
	List<ProductVariantResponse> forProduct(@PathVariable Long productId) {
		return variantService.forProduct(productId);
	}

	@PostMapping("/api/products/{productId}/variants")
	@ResponseStatus(HttpStatus.CREATED)
	ProductVariantResponse create(@PathVariable Long productId, @Valid @RequestBody ProductVariantRequest request) {
		return variantService.create(productId, request);
	}

	@GetMapping("/api/variants/{id}")
	VariantPriceStockResponse priceAndStock(@PathVariable Long id) {
		return variantService.priceAndStock(id);
	}

	@PutMapping("/api/variants/{id}")
	ProductVariantResponse update(@PathVariable Long id, @Valid @RequestBody ProductVariantRequest request) {
		return variantService.update(id, request);
	}

	@DeleteMapping("/api/variants/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		variantService.delete(id);
	}

}
