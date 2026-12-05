/* eslint-disable @next/next/no-img-element */
"use client";

// The gear on the home page, right after the flight log: the store's own categories as tabs and their products as
// tiles, eight at a time (two rows of four on a computer, four rows of two on a phone). Everything shown comes from
// the catalog: a category staff add appears here, an empty one says "coming soon". Switching a tab or a page asks
// the server for that page once (loadHomeGearPage) and keeps it, so going back is instant.
import Link from "next/link";
import { useEffect, useRef, useState, useTransition } from "react";
import type { GearCategory, GearPage } from "@/lib/server/catalog";
import { loadHomeGearPage } from "@/lib/server/gearActions";
import { GearTile } from "@/components/gear/GearTile";
import { GearTabs } from "@/components/gear/GearTabs";
import { GearPager } from "@/components/gear/GearPager";
import "@/components/gear/gear.css";

const pageKey = (categoryId: number, page: number) => `${categoryId}:${page}`;

function ComingSoon({ category }: { category: GearCategory }) {
  return (
    <div className="gsoon">
      <img className="gsoon-mark" src="/logo/logo.webp" alt="" aria-hidden="true" />
      <p className="gsoon-meta">{category.name}</p>
      <h3 className="gsoon-title">
        Coming <em>soon.</em>
      </h3>
      <p className="gsoon-line">We&apos;re still testing these. They land here first.</p>
    </div>
  );
}

export function CategoryGrid({ categories, initial }: { categories: GearCategory[]; initial: GearPage | null }) {
  const first = categories[0];
  const [activeId, setActiveId] = useState<number | null>(first?.id ?? null);
  const [shown, setShown] = useState<GearPage | null>(initial);
  const [pending, startTransition] = useTransition();
  const cache = useRef(new Map<string, GearPage>(first && initial ? [[pageKey(first.id, initial.page), initial]] : []));
  const rootRef = useRef<HTMLElement>(null);

  // the section rises in once, when it comes into view; later tab or page changes replay only the tiles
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

  if (!first || activeId === null) return null; // no categories yet: the home page simply goes on

  const active = categories.find((c) => c.id === activeId) ?? first;

  const go = (categoryId: number, page: number) => {
    const hit = cache.current.get(pageKey(categoryId, page));
    setActiveId(categoryId);
    if (hit) {
      setShown(hit);
      return;
    }
    startTransition(async () => {
      const next = await loadHomeGearPage(categoryId, page);
      cache.current.set(pageKey(categoryId, page), next);
      setShown(next);
    });
  };

  const page = shown ?? { items: [], page: 0, totalPages: 0, total: 0 };
  const empty = !pending && page.items.length === 0;

  return (
    <section ref={rootRef} className="cg" aria-labelledby="cg-title" id="gear">
      <header className="cg-head">
        <p className="cg-kicker">{"// The gear"}</p>
        <h2 id="cg-title" className="cg-title">
          Field-tested. <em>Then for sale.</em>
        </h2>
        <p className="cg-line">We wear it before we sell it.</p>
      </header>

      <GearTabs
        label="Gear categories"
        controls="cg-panel"
        active={String(active.id)}
        tabs={categories.map((c) => ({ key: String(c.id), name: c.name, count: c.count }))}
        onSelect={(key) => {
          const id = Number(key);
          if (id !== active.id) go(id, 0);
        }}
      />
      {active.description && <p className="cg-desc">{active.description}</p>}

      <div id="cg-panel" role="tabpanel" className={`cg-panel${pending ? " is-busy" : ""}`} aria-busy={pending}>
        {empty ? (
          <ComingSoon category={active} />
        ) : (
          <ul className="gt-grid" key={pageKey(active.id, page.page)}>
            {page.items.map((t, i) => (
              <GearTile key={t.id} tile={t} index={i} />
            ))}
          </ul>
        )}
      </div>

      {!empty && (
        <div className="cg-foot">
          <GearPager page={page.page} totalPages={page.totalPages} busy={pending} onGo={(p) => go(active.id, p)} />
          <Link className="cg-all" href={`/shop?category=${active.id}`}>
            See all {active.name} <span aria-hidden="true">→</span>
          </Link>
        </div>
      )}
    </section>
  );
}
