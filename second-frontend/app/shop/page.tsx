import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { GearTabs } from "@/components/gear/GearTabs";
import { GearTile } from "@/components/gear/GearTile";
import { GearPager } from "@/components/gear/GearPager";
import { GearSortSelect } from "@/components/gear/GearSortSelect";
import { ComingSoon } from "@/components/gear/ComingSoon";
import { getGearCategories, getGearPage, isGearSort, type GearCategory, type GearPage, type GearSort } from "@/lib/server/catalog";
import "@/components/gear/gear.css";
import { pageMetadata } from "@/lib/seo";

// The shop: every product of the store, or one category's, as gear tiles with their prices. The category, the page
// and the sort are in the address, so the back button, a reload and a shared link all show the same thing.
export const dynamic = "force-dynamic";
export const metadata = pageMetadata("Shop", "Helmets, apparel and printed art from Adventure Dose. Gear that has been there, on the road and in the air.", "/shop");

/** Tiles per page: three rows of four on a computer, six rows of two on a phone. */
const PAGE_SIZE = 12;
const pad = (n: number) => String(n).padStart(2, "0");

function shopHref(opts: { category?: number; sort: GearSort; page?: number }) {
  const q = new URLSearchParams();
  if (opts.category) q.set("category", String(opts.category));
  if (opts.sort !== "newest") q.set("sort", opts.sort);
  if (opts.page && opts.page > 0) q.set("page", String(opts.page + 1));
  const qs = q.toString();
  return qs ? `/shop?${qs}` : "/shop";
}

function ShopGear({
  categories,
  active,
  allCount,
  page,
  sort,
  at,
}: {
  /** which copy of the page this is (phone or computer layout): keeps ids and the pager's jump target unique */
  at: "m" | "d";
  categories: GearCategory[];
  active: GearCategory | undefined;
  allCount: number;
  page: GearPage;
  sort: GearSort;
}) {
  const title = active?.name ?? "All gear";
  const tabs = [
    { key: "all", name: "All", count: allCount, href: shopHref({ sort }) },
    ...categories.map((c) => ({ key: String(c.id), name: c.name, count: c.count, href: shopHref({ category: c.id, sort }) })),
  ];

  return (
    <section className="shop-gear" aria-labelledby={`shop-title-${at}`}>
      <header className="shop-head">
        <p className="cg-kicker">{"// The gear"}</p>
        <h1 id={`shop-title-${at}`} className="shop-title">
          {title}
        </h1>
        {active?.description && <p className="shop-desc">{active.description}</p>}
      </header>

      <GearTabs label="Categories" tabs={tabs} active={active ? String(active.id) : "all"} />

      <div className="shop-bar" id={`gear-grid-${at}`}>
        <span className="shop-count">
          {pad(page.total)} item{page.total === 1 ? "" : "s"}
        </span>
        {page.total > 1 && <GearSortSelect value={sort} />}
      </div>

      {page.items.length === 0 ? (
        <ComingSoon name={title} />
      ) : (
        <ul className="gt-grid">
          {page.items.map((t, i) => (
            <GearTile key={t.id} tile={t} index={i} showPrice />
          ))}
        </ul>
      )}

      <div className="shop-foot">
        <GearPager
          page={page.page}
          totalPages={page.totalPages}
          hrefFor={(p) => `${shopHref({ category: active?.id, sort, page: p })}#gear-grid-${at}`}
        />
      </div>
    </section>
  );
}

export default async function ShopPage({
  searchParams,
}: {
  searchParams: Promise<{ category?: string; page?: string; sort?: string }>;
}) {
  const params = await searchParams;
  const sort: GearSort = isGearSort(params.sort) ? params.sort : "newest";
  const requestedPage = params.page && /^\d{1,4}$/.test(params.page) ? Math.max(0, Number(params.page) - 1) : 0;

  const categories = await getGearCategories();
  // only one of the store's own categories can be chosen; anything else shows all the gear
  const active = categories.find((c) => String(c.id) === params.category);

  const [page, all] = await Promise.all([
    getGearPage({ categoryId: active?.id, page: requestedPage, size: PAGE_SIZE, sort }),
    active ? getGearPage({ size: 1 }) : null,
  ]);
  // a page past the end (an old link): show the last one there is
  const shown =
    page.items.length === 0 && page.totalPages > 0 && requestedPage >= page.totalPages
      ? await getGearPage({ categoryId: active?.id, page: page.totalPages - 1, size: PAGE_SIZE, sort })
      : page;
  const allCount = all ? all.total : shown.total;

  const props = { categories, active, allCount, page: shown, sort };

  return (
    <>
      {/* Mobile (< lg) */}
      <div className="lg:hidden">
        <Shell>
          <ShopGear at="m" {...props} />
        </Shell>
      </div>

      {/* Desktop (≥ lg) */}
      <div className="dk hidden lg:block">
        <DesktopHeader />
        <ShopGear at="d" {...props} />
        <DesktopFooter />
      </div>
    </>
  );
}
