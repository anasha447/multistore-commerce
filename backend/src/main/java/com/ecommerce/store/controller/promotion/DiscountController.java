package com.ecommerce.store.controller.promotion;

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
import com.ecommerce.store.dto.request.promotion.DiscountRequest;
import com.ecommerce.store.dto.response.promotion.DiscountResponse;
import com.ecommerce.store.service.interfaces.promotion.DiscountService;

@RestController
@RequiredArgsConstructor
class DiscountController {

	private final DiscountService discountService;

	@GetMapping("/api/products/{productId}/discounts")
	List<DiscountResponse> forProduct(@PathVariable Long productId) {
		return discountService.forProduct(productId);
	}

	@GetMapping("/api/discounts/{id}")
	DiscountResponse get(@PathVariable Long id) {
		return discountService.get(id);
	}

	@PostMapping("/api/discounts")
	@ResponseStatus(HttpStatus.CREATED)
	DiscountResponse create(@Valid @RequestBody DiscountRequest request) {
		return discountService.create(request);
	}

	@PutMapping("/api/discounts/{id}")
	DiscountResponse update(@PathVariable Long id, @Valid @RequestBody DiscountRequest request) {
		return discountService.update(id, request);
	}

	@DeleteMapping("/api/discounts/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		discountService.delete(id);
	}

}
