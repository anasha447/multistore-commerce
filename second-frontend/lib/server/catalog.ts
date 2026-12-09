// Server-side catalog data for storefront pages. Runs in Server Components: it calls
// the public catalog endpoints through @/lib/api (no auth needed) and assembles the
// backend DTOs into the view models the design components consume. If the backend is
// unreachable they return nothing, so pages still render: never the design's sample
// products, which a shopper could not buy.
import { api } from "@/lib/api";
import type { CategoryResponse, ProductResponse } from "@/lib/api";
import type { ProductCardData } from "@/components/product/ProductCard";
import type { CategoryTile } from "@/lib/stubs/home";

// Fallback image when a product has no images yet in the catalog: the winged-helmet mark.
const PLACEHOLDER_IMAGE = "/logo/logo.webp";

/** Top-level categories with a live product count, mapped to the nav tiles/tabs. */
export async function getStorefrontCategories(): Promise<CategoryTile[]> {
  try {
    const cats = await api.categories.list();
    const tiles = await Promise.all(
      cats.map(async (c): Promise<CategoryTile> => {
        let count = 0;
        try {
          count = (await api.products.list({ categoryId: c.id, size: 1 })).page.totalElements;
        } catch {
          // count is best-effort; leave 0 if the products call fails
        }
        return { name: c.name, count, href: `/shop?category=${c.id}` };
      }),
    );
    return tiles;
  } catch {
    return [];
  }
}

/** Newest products assembled into product cards (name, price, primary image, category). */
export async function getFeaturedProducts(limit = 8): Promise<ProductCardData[]> {
  try {
    const [page, cats] = await Promise.all([
      api.products.list({ size: limit }),
      api.categories.list().catch(() => [] as CategoryResponse[]),
    ]);
    const nameById = new Map(cats.map((c) => [c.id, c.name]));
    return await Promise.all(
      page.content.map((p) => toProductCard(p, nameById.get(p.categoryId))),
    );
  } catch {
    return [];
  }
}

export interface CategoryNavItem {
  id: number;
  name: string;
}

/** Lightweight category nav (id + name) for the shop tabs. */
export async function getCategoryNav(): Promise<CategoryNavItem[]> {
  try {
    const cats = await api.categories.list();
    return cats.map((c) => ({ id: c.id, name: c.name }));
  } catch {
    return [];
  }
}

/** A page of products as cards, optionally filtered by category. */
export async function getProductsPage(
  opts: { categoryId?: number; page?: number; size?: number } = {},
): Promise<{ items: ProductCardData[]; total: number }> {
  try {
    const [page, cats] = await Promise.all([
      api.products.list({ categoryId: opts.categoryId, page: opts.page ?? 0, size: opts.size ?? 24 }),
      api.categories.list().catch(() => [] as CategoryResponse[]),
    ]);
    const nameById = new Map(cats.map((c) => [c.id, c.name]));
    const items = await Promise.all(
      page.content.map((p) => toProductCard(p, nameById.get(p.categoryId))),
    );
    return { items, total: page.page.totalElements };
  } catch {
    return { items: [], total: 0 };
  }
}

async function toProductCard(
  product: ProductResponse,
  categoryName?: string,
): Promise<ProductCardData> {
  let image = PLACEHOLDER_IMAGE;
  let alt = product.name;
  try {
    const images = await api.images.listForProduct(product.id);
    const primary = images.find((i) => i.primary) ?? images[0];
    if (primary) {
      image = primary.url;
      alt = primary.altText || product.name;
    }
  } catch {
    // no images endpoint / none set — keep the placeholder
  }
  return {
    name: product.name,
    category: categoryName ?? "Gear",
    price: product.basePrice,
    image,
    alt,
    href: `/product/${product.slug}`,
  };
}

// ---------- the gear: the store's own categories and products, as tiles ----------

/** A top-level category as the gear tabs show it: staff's order, live count, staff's description. */
export interface GearCategory {
  id: number;
  name: string;
  slug: string;
  description: string | null;
  count: number;
}

/** One product as a gear tile. The price is the lowest a shopper pays today (after discounts). */
export interface GearTileData {
  id: number;
  name: string;
  href: string;
  image: string;
  alt: string;
  price: number;
  /** before discount, when a discount lowers the price */
  listPrice: number | null;
  soldOut: boolean;
  /** no photo yet: the image is the brand mark */
  placeholder: boolean;
}

export interface GearPage {
  items: GearTileData[];
  /** zero-based */
  page: number;
  totalPages: number;
  total: number;
}

export type GearSort = "newest" | "price-asc" | "price-desc";

const SORT_PARAM: Record<GearSort, string> = {
  newest: "createdAt,desc",
  "price-asc": "basePrice,asc",
  "price-desc": "basePrice,desc",
};

export const isGearSort = (v: unknown): v is GearSort => typeof v === "string" && v in SORT_PARAM;

/** Active top-level categories in the order staff set (then by name), each with its number of products. */
export async function getGearCategories(): Promise<GearCategory[]> {
  let cats: CategoryResponse[];
  try {
    cats = await api.categories.list();
  } catch {
    return [];
  }
  const top = cats
    .filter((c) => c.active && c.parentId == null)
    .sort((a, b) => a.displayOrder - b.displayOrder || a.name.localeCompare(b.name));
  return Promise.all(
    top.map(async (c): Promise<GearCategory> => {
      let count = 0;
      try {
        count = (await api.products.list({ categoryId: c.id, size: 1 })).page.totalElements;
      } catch {
        // the tab still shows; its count is unknown rather than wrong
      }
      return { id: c.id, name: c.name, slug: c.slug, description: c.description, count };
    }),
  );
}

/** A page of a category's products (all products when no category) as gear tiles. */
export async function getGearPage(opts: {
  categoryId?: number;
  page?: number;
  size: number;
  sort?: GearSort;
}): Promise<GearPage> {
  const page = Math.max(0, opts.page ?? 0);
  try {
    const res = await api.products.list({
      categoryId: opts.categoryId,
      page,
      size: opts.size,
      sort: SORT_PARAM[opts.sort ?? "newest"],
    });
    const items = await Promise.all(res.content.map(toGearTile));
    return { items, page: res.page.number, totalPages: res.page.totalPages, total: res.page.totalElements };
  } catch {
    return { items: [], page, totalPages: 0, total: 0 };
  }
}

async function toGearTile(p: ProductResponse): Promise<GearTileData> {
  const [images, variants] = await Promise.all([
    api.images.listForProduct(p.id).catch(() => []),
    api.variants.listForProduct(p.id).catch(() => null),
  ]);
  const primary = images.find((i) => i.primary) ?? images[0];
  const live = (variants ?? []).filter((v) => v.active);
  const cheapest = live.reduce<(typeof live)[number] | null>(
    (best, v) => (best === null || v.effectivePrice < best.effectivePrice ? v : best),
    null,
  );
  return {
    id: p.id,
    name: p.name,
    href: `/product/${p.slug}`,
    image: primary?.url ?? PLACEHOLDER_IMAGE,
    alt: primary?.altText || p.name,
    price: cheapest?.effectivePrice ?? p.basePrice,
    listPrice: cheapest && cheapest.listPrice > cheapest.effectivePrice ? cheapest.listPrice : null,
    // unknown stock (variants unreachable) is not shown as sold out
    soldOut: variants !== null && !live.some((v) => v.stockQuantity > 0),
    placeholder: !primary,
  };
}
