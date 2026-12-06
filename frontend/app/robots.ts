import type { MetadataRoute } from "next";
import { siteUrl } from "@/lib/server/siteUrl";

// Built per request: the address comes from SITE_URL or the request (lib/server/siteUrl).
export const dynamic = "force-dynamic";

export default async function robots(): Promise<MetadataRoute.Robots> {
  const base = await siteUrl();
  return {
    rules: [
      {
        userAgent: "*",
        allow: "/",
        disallow: ["/admin", "/api/", "/account", "/orders", "/checkout", "/order-confirmed", "/cart", "/login", "/wishlist", "/search"],
      },
    ],
    sitemap: new URL("/sitemap.xml", base).toString(),
  };
}
