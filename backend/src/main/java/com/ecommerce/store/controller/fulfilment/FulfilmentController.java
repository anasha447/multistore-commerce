package com.ecommerce.store.controller.fulfilment;

import com.ecommerce.store.dto.request.fulfilment.FulfilmentSkuRequest;
import com.ecommerce.store.dto.response.fulfilment.FulfilmentProductResponse;
import com.ecommerce.store.dto.response.fulfilment.FulfilmentVariantResponse;
import com.ecommerce.store.service.interfaces.fulfilment.FulfilmentSkuService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The console's Print on demand page: which variants Qikink makes (ADR-0024). ADMIN only, adventure only. */
@RestController
@RequiredArgsConstructor
class FulfilmentController {

	private final FulfilmentSkuService fulfilmentSkus;

	@GetMapping("/api/fulfilment/products")
	Page<FulfilmentProductResponse> products(@RequestParam(required = false) Boolean complete,
			@RequestParam(required = false) String search, Pageable pageable) {
		return fulfilmentSkus.products(complete, search, pageable);
	}

	@GetMapping("/api/fulfilment/products/{productId}")
	List<FulfilmentVariantResponse> variants(@PathVariable Long productId) {
		return fulfilmentSkus.variants(productId);
	}

	@PutMapping("/api/variants/{id}/fulfilment")
	FulfilmentVariantResponse link(@PathVariable Long id, @Valid @RequestBody FulfilmentSkuRequest request) {
		return fulfilmentSkus.link(id, request);
	}

	@DeleteMapping("/api/variants/{id}/fulfilment")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void unlink(@PathVariable Long id) {
		fulfilmentSkus.unlink(id);
	}

}
