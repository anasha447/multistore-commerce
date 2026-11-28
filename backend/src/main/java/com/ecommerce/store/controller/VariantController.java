package com.ecommerce.store.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.dto.response.ProductVariantResponse;
import com.ecommerce.store.service.interfaces.VariantService;

@RestController
@RequiredArgsConstructor
class VariantController {

	private final VariantService variantService;

	@GetMapping("/api/products/{productId}/variants")
	List<ProductVariantResponse> forProduct(@PathVariable Long productId) {
		return variantService.forProduct(productId);
	}

}
