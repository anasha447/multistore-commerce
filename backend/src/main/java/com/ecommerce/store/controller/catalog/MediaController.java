package com.ecommerce.store.controller.catalog;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.service.interfaces.catalog.MediaService;

/** Product images. Names are never reused, so browsers and Cloudflare may keep them for a year. */
@RestController
@RequiredArgsConstructor
class MediaController {

	private static final MediaType WEBP = MediaType.parseMediaType("image/webp");

	private final MediaService mediaService;

	@GetMapping("/media/{folder}/{name}.webp")
	ResponseEntity<byte[]> image(@PathVariable String folder, @PathVariable String name) {
		return mediaService.read(folder, name + ".webp")
			.map(bytes -> ResponseEntity.ok()
				.contentType(WEBP)
				.cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
				.body(bytes))
			.orElseGet(() -> ResponseEntity.notFound().build());
	}

}
