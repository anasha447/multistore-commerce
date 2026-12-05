"use client";

// Price, sizes and the buttons, sharing the chosen variant. Sizes are the product's own variants from the catalog
// (a product sold without sizes shows none). A sold-out size stays visible, crossed out. The price is the chosen
// size's, with the list price struck through when a discount lowers it, and a few left says so (5 or fewer).
// On a phone the buttons are a bar fixed at the bottom (sticky); on a computer they sit in the column.
import { useId, useState } from "react";
import { AddToCart } from "./AddToCart";
import { SaveButton } from "./SaveButton";
import type { ProductVariantView } from "@/lib/server/product";
import { formatMoney } from "@/lib/utils/money";

const LOW_STOCK = 5;

export function ProductBuyPanel({
  variants,
  basePrice,
  authed,
  returnTo,
  sticky = true,
}: {
  variants: ProductVariantView[];
  /** shown when the product has no variant at all */
  basePrice: number;
  authed: boolean;
  returnTo: string;
  sticky?: boolean;
}) {
  const sizeTitle = useId();
  const sized = variants.filter((v) => v.size);
  // without sizes there is one thing to buy: the hidden default variant, else the first one in stock
  const unsized = variants.filter((v) => v.defaultVariant);
  const pool = unsized.length > 0 ? unsized : variants;
  const choosable = sized.length > 0 ? sized : [pool.find((v) => v.available) ?? pool[0]].filter((v) => v !== undefined);
  const [selected, setSelected] = useState<number | null>(
    (choosable.find((v) => v.available) ?? choosable[0])?.id ?? null,
  );
  const chosen = choosable.find((v) => v.id === selected) ?? null;
  const soldOut = choosable.length > 0 && !choosable.some((v) => v.available);
  const price = chosen?.price ?? (choosable.length ? Math.min(...choosable.map((v) => v.price)) : basePrice);
  const listPrice = chosen?.listPrice ?? null;
  const few = chosen && chosen.available && chosen.stock <= LOW_STOCK ? chosen.stock : null;

  return (
    <>
      <div className="pdp-price-row">
        <span className="pdp-price">{formatMoney(price)}</span>
        {listPrice !== null && (
          <s className="pdp-was">
            <span className="sr-only">was </span>
            {formatMoney(listPrice)}
          </s>
        )}
        <span className="pdp-tax">Incl. of all taxes</span>
      </div>

      {sized.length > 0 && (
        <section className="pdp-sizes" aria-labelledby={sizeTitle}>
          <h2 id={sizeTitle} className="pdp-label">
            Size{chosen?.size ? <b>{chosen.size}</b> : null}
          </h2>
          <div className="size-row" role="radiogroup" aria-labelledby={sizeTitle}>
            {sized.map((v) => (
              <button
                key={v.id}
                type="button"
                role="radio"
                aria-checked={selected === v.id}
                aria-label={v.available ? `Size ${v.size}` : `Size ${v.size}, sold out`}
                className={`size-chip${selected === v.id ? " is-selected" : ""}${v.available ? "" : " is-out"}`}
                disabled={!v.available}
                onClick={() => setSelected(v.id)}
              >
                {v.size}
              </button>
            ))}
          </div>
        </section>
      )}

      <p className="pdp-stock" aria-live="polite">
        {soldOut ? "Sold out" : few !== null ? `Only ${few} left` : null}
      </p>

      <div className={sticky ? "sticky-cta pdp-cta" : "pdp-cta"}>
        <SaveButton variantId={selected} authed={authed} returnTo={returnTo} />
        <AddToCart variantId={soldOut ? null : selected} disabled={soldOut || choosable.length === 0} soldOut={soldOut} />
      </div>
    </>
  );
}
