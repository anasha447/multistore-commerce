/* eslint-disable @next/next/no-img-element */
"use client";

// The gear, right after the flight log: three categories as big telemetry tabs. Helmets are the flagship and not out
// yet, so their tab opens a "coming soon" panel; apparel and accessories open a shelf of cards.
//
// A card is two worlds of the brand in one: the product sits on blueprint paper with the mountain ridge lines
// (the light world), and its name and price sit on the dark field below. On hover an orange scan line passes down
// the product, the ridge lines warm to orange and the arrow moves: the card answers the hand.

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import type { ProductCardData } from "@/components/product/ProductCard";
import { formatMoney } from "@/lib/utils/money";
import "./gear.css";

export interface GearShelfData {
  categoryId: number | null;
  items: ProductCardData[];
  total: number;
}

type Key = "helmets" | "apparel" | "accessories";

const TABS: { key: Key; label: string; code: string }[] = [
  { key: "helmets", label: "Helmets", code: "H" },
  { key: "apparel", label: "Apparel", code: "A" },
  { key: "accessories", label: "Accessories", code: "X" },
];

const pad = (n: number) => String(n).padStart(2, "0");

function GearCard({ product, code, index }: { product: ProductCardData; code: string; index: number }) {
  return (
    <li className="gc" style={{ ["--gc-i" as string]: index }}>
      <Link href={product.href} className="gc-link">
        <div className="gc-media">
          <span className="gc-ridges" aria-hidden="true" />
          <img
            src={product.image}
            alt={product.alt}
            loading="lazy"
            decoding="async"
            style={product.objectPosition ? { objectPosition: product.objectPosition } : undefined}
          />
          <span className="gc-scan" aria-hidden="true" />
          <span className="gc-code" aria-hidden="true">
            {code}·{pad(index + 1)}
          </span>
          {product.badge && <span className="gc-badge">{product.badge.label}</span>}
        </div>
        <div className="gc-body">
          <span className="gc-cat">{product.category}</span>
          <h3 className="gc-name">{product.name}</h3>
          <div className="gc-row">
            <span className="gc-price">{formatMoney(product.price)}</span>
            <span className="gc-go" aria-hidden="true">
              View <i>↗</i>
            </span>
          </div>
        </div>
      </Link>
    </li>
  );
}

function ComingSoon() {
  return (
    <div className="gs-soon">
      <div className="gs-soon-art" aria-hidden="true">
        <span className="gc-ridges" />
        <img src="/assets/helmet-cutout.webp" alt="" />
        <span className="gs-soon-scan" />
      </div>
      <div className="gs-soon-copy">
        <span className="gs-soon-meta">Drop 01 · Helmets</span>
        <h3 className="gs-soon-title">
          Coming <em>soon.</em>
        </h3>
        <p>The flagship, built as serious hardware rather than one more thing on a shelf. The first drop lands here.</p>
      </div>
    </div>
  );
}

export function GearShelves({ apparel, accessories }: { apparel: GearShelfData; accessories: GearShelfData }) {
  const [active, setActive] = useState<Key>("apparel");
  const rootRef = useRef<HTMLElement>(null);
  const shelves: Record<Exclude<Key, "helmets">, GearShelfData> = { apparel, accessories };

  // the section rises in once; switching tabs replays the cards' entrance (they are re-keyed)
  useEffect(() => {
    const root = rootRef.current;
    if (!root) return;
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      root.classList.add("is-in");
      return;
    }
    root.classList.add("is-armed");
    const io = new IntersectionObserver(
      ([e]) => {
        if (!e.isIntersecting) return;
        root.classList.add("is-in");
        io.disconnect();
      },
      { rootMargin: "0px 0px -15% 0px" },
    );
    io.observe(root);
    return () => io.disconnect();
  }, []);

  const tab = TABS.find((t) => t.key === active)!;
  const shelf = active === "helmets" ? null : shelves[active];

  return (
    <section ref={rootRef} className="gs" aria-labelledby="gs-title">
      <header className="gs-head">
        <p className="gs-eyebrow">The gear · Field-tested</p>
        <h2 id="gs-title" className="gs-title">
          Gear that flew <em>first.</em>
        </h2>
      </header>

      <div className="gs-tabs" role="tablist" aria-label="Gear categories">
        {TABS.map((t, i) => {
          const count = t.key === "helmets" ? null : shelves[t.key].total;
          return (
            <button
              key={t.key}
              type="button"
              role="tab"
              id={`gs-tab-${t.key}`}
              aria-selected={active === t.key}
              aria-controls="gs-panel"
              className={`gs-tab${active === t.key ? " is-active" : ""}`}
              onClick={() => setActive(t.key)}
            >
              <span className="gs-tab-no">{pad(i + 1)}</span>
              <span className="gs-tab-name">{t.label}</span>
              <span className="gs-tab-count">{count === null ? "Soon" : `${pad(count)} items`}</span>
            </button>
          );
        })}
      </div>

      <div id="gs-panel" role="tabpanel" aria-labelledby={`gs-tab-${active}`} className="gs-panel" key={active}>
        {active === "helmets" && <ComingSoon />}
        {shelf && shelf.items.length > 0 && (
          <>
            <ul className="gs-grid">
              {shelf.items.map((p, i) => (
                <GearCard key={p.href} product={p} code={tab.code} index={i} />
              ))}
            </ul>
            {shelf.total > shelf.items.length && shelf.categoryId !== null && (
              <Link className="gs-all" href={`/shop?category=${shelf.categoryId}`}>
                All {tab.label.toLowerCase()} · {pad(shelf.total)} ↗
              </Link>
            )}
          </>
        )}
        {shelf && shelf.items.length === 0 && (
          <p className="gs-empty">
            <span>{tab.label}:</span> on its way to the shelf. Check back soon.
          </p>
        )}
      </div>
    </section>
  );
}
