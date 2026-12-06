import type { Metadata } from "next";
import Link from "next/link";
import { SiteHeader } from "@/components/layout/SiteHeader";
import { SiteFooter } from "@/components/layout/SiteFooter";

export const metadata: Metadata = { title: "Page not found — Matessa", robots: { index: false, follow: false } };

export default function NotFound() {
  return (
    <>
      <SiteHeader />
      <main className="mx-auto flex min-h-[60vh] max-w-[640px] flex-col items-center justify-center px-5 py-16 text-center">
        <p className="font-body text-sm font-semibold uppercase tracking-[0.2em] text-orange">404</p>
        <h1 className="mt-2 font-heading text-[clamp(28px,4vw,40px)] font-bold text-darkgreen">This page has wandered off</h1>
        <p className="mt-4 font-body text-[16px] leading-[1.7] text-gray-600">
          There&apos;s nothing at this address. The blend may have moved, or the link has a typo.
        </p>
        <div className="mt-8 flex gap-3">
          <Link href="/shop" className="rounded-full bg-green px-6 py-3 font-body text-sm font-semibold text-white hover:bg-darkgreen">
            Shop the blends
          </Link>
          <Link href="/" className="rounded-full border border-darkgreen px-6 py-3 font-body text-sm font-semibold text-darkgreen">
            Home
          </Link>
        </div>
      </main>
      <SiteFooter variant="minimal" />
    </>
  );
}
