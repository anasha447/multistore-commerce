"use client";

// The variant the shopper has chosen, shared on the product page: the buy panel sets it, the story under it follows it.
// The page draws two layouts (phone and computer), each with its own buy panel; both share this one choice. A variant's
// own description is its story; a variant without one, or a product without variations, tells the product's (ADR-0022).
import { createContext, useContext, useState } from "react";
import type { ProductVariantView } from "@/lib/server/product";
import { RichText } from "@/components/ui/RichText";

interface Choice {
  chosen: number | null;
  choose: (id: number | null) => void;
}

const VariantChoiceContext = createContext<Choice | null>(null);

export function VariantChoiceProvider({ initial, children }: { initial: number | null; children: React.ReactNode }) {
  const [chosen, choose] = useState<number | null>(initial);
  return <VariantChoiceContext.Provider value={{ chosen, choose }}>{children}</VariantChoiceContext.Provider>;
}

/** The shared choice inside a provider; a panel outside one keeps its own. */
export function useVariantChoice(initial: number | null): Choice {
  const shared = useContext(VariantChoiceContext);
  const [chosen, choose] = useState<number | null>(initial);
  return shared ?? { chosen, choose };
}

export function VariantStory({ productDescription, variants }: { productDescription: string | null; variants: ProductVariantView[] }) {
  const { chosen } = useVariantChoice(null);
  const text = variants.find((v) => v.id === chosen)?.description || productDescription;
  if (!text) return null;
  return (
    <section className="pdp-story">
      <h2 className="pdp-label">The story</h2>
      <RichText text={text} className="pdp-story-text" />
    </section>
  );
}
