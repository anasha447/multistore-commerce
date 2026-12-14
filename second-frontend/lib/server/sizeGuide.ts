// The size chart of a subcategory (issue #253): one image per category, public/size-guides/<category slug>.<ext>.
// The product page shows a Size guide button only when its category has one.
import { existsSync } from "node:fs";
import { join } from "node:path";

const KINDS = ["webp", "png", "jpg"] as const;
const SLUG = /^[a-z0-9-]+$/;

/** The chart's public path, or null when the category has none. */
export function sizeGuideFor(categorySlug: string | null): string | null {
  if (!categorySlug || !SLUG.test(categorySlug)) return null;
  for (const kind of KINDS) {
    const file = `${categorySlug}.${kind}`;
    if (existsSync(join(process.cwd(), "public", "size-guides", file))) return `/size-guides/${file}`;
  }
  return null;
}
