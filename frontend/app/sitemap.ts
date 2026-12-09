import type { MetadataRoute } from "next";
import { api } from "@/lib/api";
import { siteUrl } from "@/lib/server/siteUrl";

// The public pages and every active product. Built per request from the shared catalog reads (a minute old at most).
export const dynamic = "force-dynamic";

const PAGES = ["/", "/shop", "/about", "/what-is-mate", "/contact", "/track", "/privacy-policy"];
const PAGE_SIZE = 100;
const MAX_PAGES = 20;

export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  const base = await siteUrl();
  const at = (path: string) => new URL(path, base).toString();
  const entries: MetadataRoute.Sitemap = PAGES.map((p) => ({ url: at(p) }));
  try {
    for (let page = 0; page < MAX_PAGES; page++) {
      const res = await api.products.list({ page, size: PAGE_SIZE });
      for (const p of res.content) entries.push({ url: at(`/product/${encodeURIComponent(p.slug)}`) });
      if (page + 1 >= res.page.totalPages) break;
    }
  } catch {
    // the shop is busy: the static pages are still worth listing
  }
  return entries;
}
