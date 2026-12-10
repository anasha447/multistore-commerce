import type { CategoryResponse } from "@/lib/api";

/** Every category of the tree (GET /api/categories/tree) in one list, each after its parent. GET /api/categories
 *  holds the top level only, so anything that names or picks a product's category reads the tree. */
export function allCategories(tree: CategoryResponse[]): CategoryResponse[] {
  return tree.flatMap((c) => [c, ...allCategories(c.children ?? [])]);
}
