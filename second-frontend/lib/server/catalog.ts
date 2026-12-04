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

export interface GearShelf {
  /** the backend category this shelf shows, if the catalog has one */
  categoryId: number | null;
  items: ProductCardData[];
  total: number;
}

const SHELF_MATCH = {
  apparel: /appar|cloth|wear|shirt|tee|hood/i,
  accessories: /accessor|bag|cap|glove|patch|sticker/i,
} as const;

/**
 * The home page's gear shelves: apparel and accessories, each from the catalog category whose name matches.
 * Helmets have no shelf yet (coming soon). A shelf with no matching category, or an unreachable backend, is empty.
 */
export async function getGearShelves(perShelf = 12): Promise<Record<keyof typeof SHELF_MATCH, GearShelf>> {
  const empty = (): GearShelf => ({ categoryId: null, items: [], total: 0 });
  let cats: CategoryResponse[];
  try {
    cats = await api.categories.list();
  } catch {
    return { apparel: empty(), accessories: empty() };
  }
  const shelf = async (re: RegExp): Promise<GearShelf> => {
    const cat = cats.find((c) => re.test(c.name));
    if (!cat) return empty();
    const { items, total } = await getProductsPage({ categoryId: cat.id, size: perShelf });
    return { categoryId: cat.id, items, total };
  };
  const [apparel, accessories] = await Promise.all([shelf(SHELF_MATCH.apparel), shelf(SHELF_MATCH.accessories)]);
  return { apparel, accessories };
}
