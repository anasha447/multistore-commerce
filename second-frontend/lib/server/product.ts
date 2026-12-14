// Server-side product-detail assembly for the PDP: product + images + variants +
// review summary, mapped into one view model. Public endpoints (no auth). Returns
// null when the product doesn't exist so the route can render notFound().
import { api, ApiError } from "@/lib/api";
import type { ProductImageResponse, ProductResponse } from "@/lib/api";

export interface ProductVariantView {
  id: number;
  size: string | null;
  color: string | null;
  sku: string;
  stock: number;
  available: boolean;
  /** what the shopper pays now (after the best discount) */
  price: number;
  /** before discount; null when no discount lowers the price */
  listPrice: number | null;
  /** the hidden variant of a product sold without sizes */
  defaultVariant: boolean;
  /** this variant's own description, or null (then the product's is shown) */
  description: string | null;
}

export interface ProductImageView {
  url: string;
  alt: string;
}

export interface ProductDetail {
  id: number;
  slug: string;
  name: string;
  categoryId: number;
  categoryName: string;
  /** null when the category could not be read */
  categorySlug: string | null;
  brand: string;
  description: string | null;
  /** lowest variant price, or the product base price */
  price: number;
  /** display SKU (variant SKU with the size suffix stripped) */
  sku: string;
  images: ProductImageView[];
  /** no photo yet: images holds the brand mark */
  placeholder: boolean;
  variants: ProductVariantView[];
  rating: number | null;
  reviewCount: number;
}

// No photo yet: the winged mark stands in (styled light and quiet on the dark frame).
const FALLBACK_IMAGE = "/logo/logo.webp";

export async function getProductDetail(id: number): Promise<ProductDetail | null> {
  try {
    return await assemble(await api.products.get(id));
  } catch (error) {
    return missing(error);
  }
}

/** PDP by slug — used for opaque, SEO-friendly product URLs (/product/<slug>). */
export async function getProductDetailBySlug(slug: string): Promise<ProductDetail | null> {
  try {
    return await assemble(await api.products.getBySlug(slug));
  } catch (error) {
    return missing(error);
  }
}

/** Only "no such product" is a 404 page; a busy or unreachable shop shows the error page instead (ADR-0016, third amendment). */
function missing(error: unknown): null {
  if (error instanceof ApiError && (error.status === 404 || error.status === 400)) return null;
  throw error;
}

async function assemble(product: ProductResponse): Promise<ProductDetail> {
  const id = product.id;
  const [images, variants, summary, category] = await Promise.all([
    api.images.listForProduct(id).catch(() => [] as ProductImageResponse[]),
    api.variants.listForProduct(id).catch(() => []),
    api.reviews.summary(id).catch(() => null),
    // by its id, so a product in a subcategory is named too (the plain list holds the top level only)
    api.categories.get(product.categoryId).catch(() => null),
  ]);

  const categoryName = category?.name ?? "Gear";

  const variantViews: ProductVariantView[] = variants
    .filter((v) => v.active)
    .map((v) => ({
      id: v.id,
      size: v.size,
      color: v.color,
      sku: v.sku,
      stock: v.stockQuantity,
      available: v.stockQuantity > 0,
      price: v.effectivePrice,
      listPrice: v.listPrice > v.effectivePrice ? v.listPrice : null,
      defaultVariant: v.defaultVariant,
      description: v.description ?? null,
    }));

  const prices = variantViews.map((v) => v.price).filter((p): p is number => typeof p === "number");
  const price = prices.length ? Math.min(...prices) : product.basePrice;

  const imageViews: ProductImageView[] = [...images]
    .sort((a, b) => Number(b.primary) - Number(a.primary) || a.displayOrder - b.displayOrder)
    .map((i) => ({ url: i.url, alt: i.altText || product.name }));
  const placeholder = imageViews.length === 0;
  if (placeholder) imageViews.push({ url: FALLBACK_IMAGE, alt: product.name });

  const sku = (variantViews[0]?.sku ?? "").replace(/-(XS|S|M|L|XL|XXL|OS)$/i, "");

  return {
    id: product.id,
    slug: product.slug,
    name: product.name,
    categoryId: product.categoryId,
    categoryName,
    categorySlug: category?.slug ?? null,
    brand: product.brand,
    description: product.description,
    price,
    sku,
    images: imageViews,
    placeholder,
    variants: variantViews,
    rating: summary?.averageRating ?? null,
    reviewCount: summary?.reviewCount ?? 0,
  };
}
