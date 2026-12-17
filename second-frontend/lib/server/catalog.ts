// Server-side catalog data for storefront pages. Runs in Server Components: it calls
// the public catalog endpoints through @/lib/api (no auth needed) and assembles the
// backend DTOs into the view models the design components consume. If the backend is
// unreachable they return nothing, so pages still render: never the design's sample
// products, which a shopper could not buy.
import { api } from "@/lib/api";
import type { CategoryResponse, ProductResponse } from "@/lib/api";

// Fallback image when a product has no images yet in the catalog: the winged-helmet mark.
const PLACEHOLDER_IMAGE = "/logo/logo.webp";

// ---------- the gear: the store's own categories and products, as tiles ----------

/** A top-level category as the gear tabs show it: staff's order, live count, staff's description. */
export interface GearCategory {
  id: number;
  name: string;
  slug: string;
  description: string | null;
  count: number;
  /** the categories right below it; empty unless asked for */
  subcategories: GearCategory[];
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

/** Active top-level categories in the order staff set (then by name), each with its number of products, counting
 *  the products of its subcategories too. */
export async function getGearCategories(opts?: { withSubcategories?: boolean }): Promise<GearCategory[]> {
  let cats: CategoryResponse[];
  try {
    cats = opts?.withSubcategories ? await api.categories.tree() : await api.categories.list();
  } catch {
    return [];
  }
  return countGear(
    cats.filter((c) => c.parentId == null),
    opts?.withSubcategories ? 1 : 0,
  );
}

async function countGear(cats: CategoryResponse[], levelsBelow: number): Promise<GearCategory[]> {
  const shown = cats
    .filter((c) => c.active)
    .sort((a, b) => a.displayOrder - b.displayOrder || a.name.localeCompare(b.name));
  return Promise.all(
    shown.map(async (c): Promise<GearCategory> => {
      let count = 0;
      try {
        count = (await api.products.list({ categoryId: c.id, includeSubcategories: true, size: 1 })).page.totalElements;
      } catch {
        // the tab still shows; its count is unknown rather than wrong
      }
      const subcategories = levelsBelow > 0 ? await countGear(c.children ?? [], levelsBelow - 1) : [];
      return { id: c.id, name: c.name, slug: c.slug, description: c.description, count, subcategories };
    }),
  );
}

/** A page of a category's products, its subcategories' too (all products when no category), as gear tiles. */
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
      includeSubcategories: opts.categoryId !== undefined ? true : undefined,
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
