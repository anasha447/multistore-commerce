import type { Metadata } from "next";
import { SiteHeader } from "@/components/layout/SiteHeader";
import { SiteFooter } from "@/components/layout/SiteFooter";
import { ShopHero } from "@/components/shop/ShopHero";
import { ShopTabs } from "@/components/shop/ShopTabs";
import { ProductCard } from "@/components/product/ProductCard";
import { getCategoryNav, getProductsPage } from "@/lib/server/catalog";

export const dynamic = "force-dynamic";

export const metadata: Metadata = { title: "Shop — Matessa" };

const PAGE_SIZE = 24;

export default async function ShopPage({
  searchParams,
}: {
  searchParams: Promise<{ category?: string; page?: string }>;
}) {
  const params = await searchParams;
  const page = params.page && /^\d{1,4}$/.test(params.page) ? Number(params.page) : 0;

  const categories = await getCategoryNav();
  // only one of the store's own categories can be chosen; anything else shows all products
  const active = categories.find((c) => String(c.id) === params.category);
  const categoryId = active?.id;
  const { items, total } = await getProductsPage({ categoryId, page, size: PAGE_SIZE });
  const pages = Math.max(1, Math.ceil(total / PAGE_SIZE));

  return (
    <>
      <SiteHeader />
      <main className="min-h-[70svh]">
        <ShopHero title={active?.name ?? "Products"} />
        <div className="mx-auto max-w-[1200px] px-5 py-10 nav:px-8 nav:py-14">
          <ShopTabs categories={categories} activeId={categoryId} />

          {items.length === 0 ? (
            <p className="py-24 text-center text-gray-500">Nothing here yet — new blends are on their way.</p>
          ) : (
            <div className="mt-10 grid grid-cols-2 gap-x-4 gap-y-8 nav:grid-cols-3 nav:gap-x-6 nav:gap-y-10 lg:grid-cols-4">
              {items.map((p) => (
                <ProductCard key={p.href} product={p} />
              ))}
            </div>
          )}

          {pages > 1 && (
            <nav aria-label="Pages" className="mt-12 flex items-center justify-center gap-2">
              {Array.from({ length: pages }).map((_, i) => {
                const qs = new URLSearchParams();
                if (categoryId) qs.set("category", String(categoryId));
                if (i > 0) qs.set("page", String(i));
                const href = `/shop${qs.size ? `?${qs}` : ""}`;
                return (
                  <a
                    key={i}
                    href={href}
                    aria-current={i === page ? "page" : undefined}
                    className={`grid h-9 w-9 place-items-center rounded-full font-body text-sm font-bold transition-colors ${
                      i === page ? "bg-darkgreen text-craemy" : "bg-white text-darkgreen hover:text-orange"
                    }`}
                  >
                    {i + 1}
                  </a>
                );
              })}
            </nav>
          )}
        </div>
      </main>
      <SiteFooter variant="full" />
    </>
  );
}
