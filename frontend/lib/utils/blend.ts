// Which of the three Matessa blends a product is, from its slug or name, so the home page's "Our Blends" cards get the
// right pouch art, pattern colour and order whatever slug the product was saved with ("masala-mate", "masala", …).
export type BlendKey = "masala" | "lemon" | "raw";

export const BLEND_ORDER: BlendKey[] = ["masala", "lemon", "raw"];

export function blendKey(slug: string, name = ""): BlendKey | null {
  const text = `${slug} ${name}`.toLowerCase();
  if (text.includes("masala")) return "masala";
  if (text.includes("lemon")) return "lemon";
  // "row" too: the catalogue spells Raw "matessa Row" (matessa-row)
  if (/\b(raw|row)\b/.test(text.replace(/-/g, " "))) return "raw";
  return null;
}
