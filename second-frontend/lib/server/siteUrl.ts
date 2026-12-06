// The public address of this storefront, for canonical links, share previews, robots.txt and the sitemap.
// SITE_URL (e.g. https://adventuredose.in) wins when set; otherwise the address the visitor used, as Caddy passed it
// on (Cloudflare keeps the real host). Server-only.
import { headers } from "next/headers";

export async function siteUrl(): Promise<URL> {
  const fixed = process.env.SITE_URL;
  if (fixed) {
    try {
      return new URL(fixed);
    } catch {
      /* not a URL: fall back to the request */
    }
  }
  const h = await headers();
  const host = h.get("x-forwarded-host") ?? h.get("host") ?? "localhost:3200";
  const local = /^(localhost|127\.0\.0\.1)(:\d+)?$/.test(host);
  return new URL(`${local ? "http" : "https"}://${host}`);
}
