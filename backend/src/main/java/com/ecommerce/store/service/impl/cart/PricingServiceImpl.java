package com.ecommerce.store.service.impl.cart;

import java.time.Clock;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.model.catalog.Product;
import com.ecommerce.store.model.catalog.ProductVariant;
import com.ecommerce.store.model.promotion.Discount;
import com.ecommerce.store.repository.catalog.CategoryRepository;
import com.ecommerce.store.repository.catalog.ProductRepository;
import com.ecommerce.store.repository.catalog.ProductVariantRepository;
import com.ecommerce.store.repository.promotion.DiscountRepository;
import com.ecommerce.store.service.interfaces.cart.PricingService;
import com.ecommerce.store.service.support.Prices;
import com.ecommerce.store.service.support.Pricing;

/** Four statements for any basket: variants, their products, the category paths, the discounts that apply now. */
@Service
@RequiredArgsConstructor
class PricingServiceImpl implements PricingService {

	private final ProductVariantRepository variants;

	private final ProductRepository products;

	private final CategoryRepository categories;

	private final DiscountRepository discounts;

	private final Clock clock;

	@Override
	@Transactional(readOnly = true)
	public Pricing.Quote quote(List<Pricing.Line> lines) {
		List<Pricing.Line> merged = Pricing.merge(lines);
		if (merged.isEmpty()) {
			return Pricing.quote(merged, Map.of());
		}
		List<ProductVariant> found = variants.findAllById(merged.stream().map(Pricing.Line::variantId).toList());
		if (found.isEmpty()) {
			return Pricing.quote(merged, Map.of());
		}
		Map<Long, Product> byId = products.findAllById(found.stream().map(ProductVariant::getProductId).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		Map<Long, Set<Long>> paths = new HashMap<>();
		categories.findPaths(byId.values().stream().map(Product::getCategoryId).collect(Collectors.toSet()))
			.forEach(step -> paths.computeIfAbsent(step.getStart(), start -> new HashSet<>()).add(step.getId()));
		Set<Long> allCategories = paths.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
		List<Discount> applying = discounts.findApplyingToAny(byId.keySet(), allCategories, clock.instant());

		Map<Long, Pricing.Priced> priced = new HashMap<>();
		for (ProductVariant variant : found) {
			Product product = byId.get(variant.getProductId());
			Set<Long> path = paths.getOrDefault(product.getCategoryId(), Set.of());
			List<Pricing.Reduction> reductions = applying.stream()
				.filter(d -> product.getId().equals(d.getProductId()) || path.contains(d.getCategoryId()))
				.map(d -> new Pricing.Reduction(d.getType(), d.getValue()))
				.toList();
			priced.put(variant.getId(), new Pricing.Priced(variant.getId(), product.getName(), variant.getSku(),
					Prices.list(variant, product),
					product.isActive() && variant.isActive(), reductions));
		}
		return Pricing.quote(merged, priced);
	}

}
