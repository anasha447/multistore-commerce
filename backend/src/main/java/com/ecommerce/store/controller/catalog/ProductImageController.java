package com.ecommerce.store.controller.catalog;

import java.io.IOException;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.ecommerce.store.dto.request.catalog.ProductImageRequest;
import com.ecommerce.store.dto.response.catalog.ProductImageResponse;
import com.ecommerce.store.model.enums.RateLimitRule;
import com.ecommerce.store.security.ratelimit.RateLimited;
import com.ecommerce.store.service.interfaces.catalog.ProductImageService;

@RestController
@RequiredArgsConstructor
class ProductImageController {

	private final ProductImageService imageService;

	@GetMapping("/api/products/{productId}/images")
	List<ProductImageResponse> forProduct(@PathVariable Long productId) {
		return imageService.forProduct(productId);
	}

	@PostMapping("/api/products/{productId}/images")
	@ResponseStatus(HttpStatus.CREATED)
	ProductImageResponse add(@PathVariable Long productId, @Valid @RequestBody ProductImageRequest request) {
		return imageService.add(productId, request);
	}

	@PostMapping("/api/products/{productId}/images/upload")
	@RateLimited(RateLimitRule.UPLOAD)
	@ResponseStatus(HttpStatus.CREATED)
	ProductImageResponse upload(@PathVariable Long productId, @RequestParam("file") MultipartFile file,
			@RequestParam(required = false) Long variantId, @RequestParam(required = false) String altText,
			@RequestParam(defaultValue = "0") int displayOrder, @RequestParam(defaultValue = "false") boolean primary)
			throws IOException {
		return imageService.upload(productId, file.getBytes(), variantId, altText, displayOrder, primary);
	}

	@PutMapping("/api/images/{imageId}")
	ProductImageResponse update(@PathVariable Long imageId, @Valid @RequestBody ProductImageRequest request) {
		return imageService.update(imageId, request);
	}

	@DeleteMapping("/api/images/{imageId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long imageId) {
		imageService.delete(imageId);
	}

}
