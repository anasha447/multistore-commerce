import type { ProductVariantView } from "@/lib/server/product";

/** What a shopper can choose: the sizes, or, without sizes, the one thing to buy (the hidden default variant, else the
 *  first one in stock). */
export function choosableVariants(variants: ProductVariantView[]): ProductVariantView[] {
  const sized = variants.filter((v) => v.size);
  if (sized.length > 0) return sized;
  const unsized = variants.filter((v) => v.defaultVariant);
  const pool = unsized.length > 0 ? unsized : variants;
  return [pool.find((v) => v.available) ?? pool[0]].filter((v) => v !== undefined);
}

/** The variant chosen when the page opens: the first one in stock, else the first one. */
export function firstChoice(variants: ProductVariantView[]): number | null {
  const choosable = choosableVariants(variants);
  return (choosable.find((v) => v.available) ?? choosable[0])?.id ?? null;
}
