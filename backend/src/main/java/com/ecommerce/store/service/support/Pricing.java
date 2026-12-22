package com.ecommerce.store.service.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.enums.DiscountType;

/**
 * The pricing rules (CHECKOUT-AND-ORDERS section 1), and the only place they live. Cart, guest pricing, coupon
 * preview and checkout all come here. No Spring and no database: callers bring the rows, checkout fresh ones.
 */
public final class Pricing {

	public static final int MAX_UNITS = 20;

	public static final int MAX_LINES = 50;

	private static final BigDecimal ZERO = new BigDecimal("0.00");

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private Pricing() {
	}

	public record Line(Long variantId, int quantity) {
	}

	/** A discount or a coupon: a percentage or a fixed amount off. */
	public record Reduction(DiscountType type, BigDecimal value) {
	}

	/** A variant as it is sold now: its list price and the discounts that apply to it at this moment. */
	public record Priced(Long variantId, String productName, String sku, BigDecimal listPrice, boolean available,
			Collection<Reduction> discounts) {
	}

	/** Name, SKU and unitPrice are null for a variant that does not exist; lineTotal is null when the line is not available. */
	public record QuotedLine(Long variantId, String productName, String sku, int quantity, BigDecimal unitPrice,
			BigDecimal lineTotal, boolean available) {
	}

	public record Quote(List<QuotedLine> lines, BigDecimal subtotal) {
	}

	/** Lines for the same variant become one, in the order first seen; then the limits are checked. */
	public static List<Line> merge(List<Line> lines) {
		Map<Long, Integer> merged = new LinkedHashMap<>();
		for (Line line : lines) {
			if (line.quantity() < 1) {
				throw ApiException.badRequest("Quantity must be at least 1");
			}
			merged.merge(line.variantId(), line.quantity(), Integer::sum);
		}
		if (merged.size() > MAX_LINES) {
			throw ApiException.badRequest("A basket can hold at most " + MAX_LINES + " different items");
		}
		merged.forEach((variantId, quantity) -> {
			if (quantity > MAX_UNITS) {
				throw ApiException.badRequest("At most " + MAX_UNITS + " units of one item: " + variantId);
			}
		});
		return merged.entrySet().stream().map(entry -> new Line(entry.getKey(), entry.getValue())).toList();
	}

	/** The list price after the single discount that gives the lowest price. Never below 0. */
	public static BigDecimal effective(BigDecimal listPrice, Collection<Reduction> discounts) {
		BigDecimal best = money(listPrice);
		for (Reduction discount : discounts) {
			BigDecimal off = (discount.type() == DiscountType.PERCENTAGE) ? percent(listPrice, discount.value()) : discount.value();
			best = best.min(money(listPrice.subtract(off).max(BigDecimal.ZERO)));
		}
		return best;
	}

	/** Every line priced; the subtotal counts only the lines that can be sold. */
	public static Quote quote(List<Line> lines, Map<Long, Priced> variants) {
		List<QuotedLine> quoted = new ArrayList<>();
		BigDecimal subtotal = ZERO;
		for (Line line : merge(lines)) {
			Priced variant = variants.get(line.variantId());
			if (variant == null) {
				quoted.add(new QuotedLine(line.variantId(), null, null, line.quantity(), null, null, false));
				continue;
			}
			BigDecimal unit = effective(variant.listPrice(), variant.discounts());
			BigDecimal total = variant.available() ? unit.multiply(BigDecimal.valueOf(line.quantity())) : null;
			quoted.add(new QuotedLine(line.variantId(), variant.productName(), variant.sku(), line.quantity(), unit, total,
					variant.available()));
			subtotal = (total == null) ? subtotal : subtotal.add(total);
		}
		return new Quote(List.copyOf(quoted), money(subtotal));
	}

	/** A percentage of the subtotal or the fixed value, never more than the subtotal. */
	public static BigDecimal couponAmount(Reduction coupon, BigDecimal subtotal) {
		BigDecimal amount = (coupon.type() == DiscountType.PERCENTAGE) ? percent(subtotal, coupon.value()) : coupon.value();
		return money(amount.min(subtotal).max(BigDecimal.ZERO));
	}

	/** Subtotal less the coupon amount, never below 0. */
	public static BigDecimal total(BigDecimal subtotal, BigDecimal couponAmount) {
		return money(subtotal.subtract(couponAmount).max(BigDecimal.ZERO));
	}

	/** The reduction is rounded to two decimals first. */
	private static BigDecimal percent(BigDecimal amount, BigDecimal percentage) {
		return amount.multiply(percentage).divide(HUNDRED, 2, RoundingMode.HALF_UP);
	}

	private static BigDecimal money(BigDecimal amount) {
		return amount.setScale(2, RoundingMode.HALF_UP);
	}

}
