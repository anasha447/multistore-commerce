// Server-side admin catalog data: category tree + product list, and a single product's
// full editing view (product + variants + images). Public catalog reads via api.*;
// nothing here is owner-scoped (staff role is enforced by the backend on writes).
import { api } from "@/lib/api";
import { serverGet } from "@/lib/server/session";
import { getPodLinkCounts } from "@/lib/server/fulfilment";
import type {
  CategoryResponse,
  Page,
  ProductImageResponse,
  ProductResponse,
  ProductVariantResponse,
} from "@/lib/api";

export interface CatalogCategory extends CategoryResponse {
  depth: number;
}

export interface CatalogProductRow {
  id: number;
  name: string;
  slug: string;
  categoryName: string;
  basePrice: number;
  active: boolean;
  variantCount: number;
  lowStock: number;
  outOfStock: number;
  /** Variants Qikink makes (ADR-0024); 0 for a manager, who cannot see the links. */
  podLinked: number;
}

export type CatalogStatus = "all" | "active" | "inactive";

export interface AdminCatalog {
  /** Every active category, subcategories included, each after its parent: a product may sit in any of them. */
  categories: CategoryResponse[];
  categoryTree: CatalogCategory[];
  products: CatalogProductRow[];
  /** How many products match the filters; the list shows at most SHOWN of them. */
  matching: number;
  status: CatalogStatus;
  categoryId: number | null;
}

/** Rows shown at once: each row reads its variants for the stock column. */
const SHOWN = 100;

/** Flatten the category tree with depth for indented display. */
function flatten(nodes: CategoryResponse[], depth: number, out: CatalogCategory[]): void {
  for (const n of nodes) {
    out.push({ ...n, depth });
    if (n.children && n.children.length) flatten(n.children, depth + 1, out);
  }
}

export async function getAdminCatalog(categoryId?: number, status: CatalogStatus = "all"): Promise<AdminCatalog> {
  // with the staff token, and includeInactive unless only active ones are wanted, so a deactivated product stays
  // in the list with its status; the public list (active only) if that read fails. The backend filters a category
  // exactly (not its children) and active ones only; "inactive" is the rest, picked here.
  const query = new URLSearchParams({ size: status === "active" ? String(SHOWN) : "1000" });
  if (status !== "active") query.set("includeInactive", "true");
  if (categoryId !== undefined) query.set("categoryId", String(categoryId));
  // the tree, not /api/categories: that one lists the top level only, so subcategories were missing
  const [tree, page, pod] = await Promise.all([
    api.categories.tree().catch(() => [] as CategoryResponse[]),
    serverGet<Page<ProductResponse>>(`/api/products?${query}`).then(
      (p) => p ?? api.products.list({ categoryId, size: SHOWN }).catch(() => null),
    ),
    getPodLinkCounts(),
  ]);
  const found = (page?.content ?? ([] as ProductResponse[])).filter((p) => status !== "inactive" || !p.active);
  const matching = status === "active" ? (page?.page.totalElements ?? found.length) : found.length;

  const categoryTree: CatalogCategory[] = [];
  flatten(tree, 0, categoryTree);
  const catName = new Map(categoryTree.map((c) => [c.id, c.name]));

  const products: CatalogProductRow[] = await Promise.all(
    found.slice(0, SHOWN).map(async (p) => {
      const variants = await api.variants.listForProduct(p.id).catch(() => [] as ProductVariantResponse[]);
      const active = variants.filter((v) => v.active);
      return {
        id: p.id,
        name: p.name,
        slug: p.slug,
        categoryName: catName.get(p.categoryId) ?? "—",
        basePrice: p.basePrice,
        active: p.active,
        variantCount: variants.length,
        lowStock: active.filter((v) => v.stockQuantity > 0 && v.stockQuantity < v.restockLevel).length,
        outOfStock: active.filter((v) => v.stockQuantity === 0).length,
        podLinked: pod.get(p.id) ?? 0,
      };
    }),
  );

  return { categories: categoryTree, categoryTree, products, matching, status, categoryId: categoryId ?? null };
}

export interface AdminProductDetail {
  product: ProductResponse;
  categoryName: string;
  variants: ProductVariantResponse[];
  images: ProductImageResponse[];
}

export async function getAdminProductDetail(id: number): Promise<AdminProductDetail | null> {
  let product: ProductResponse;
  try {
    product = await api.products.get(id);
  } catch {
    return null;
  }
  const [variants, images, cats] = await Promise.all([
    api.variants.listForProduct(id).catch(() => [] as ProductVariantResponse[]),
    api.images.listForProduct(id).catch(() => [] as ProductImageResponse[]),
    api.categories.tree().catch(() => [] as CategoryResponse[]),
  ]);
  const all: CatalogCategory[] = [];
  flatten(cats, 0, all);
  return {
    product,
    categoryName: all.find((c) => c.id === product.categoryId)?.name ?? "—",
    variants,
    images,
  };
}
