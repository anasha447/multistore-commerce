"use client";

import Link from "next/link";

// Shown when a page cannot be built because the shop is busy or unreachable (ADR-0016, third amendment).
// Before this, such a product page said "not found", which told shoppers a product was gone when it was not.
export default function ErrorPage({ reset }: { error: Error & { digest?: string }; reset: () => void }) {
  return (
    <main className="mx-auto flex min-h-[60vh] max-w-[640px] flex-col items-center justify-center px-5 py-16 text-center">
      <h1 className="font-heading text-[clamp(28px,4vw,40px)] font-bold text-darkgreen">The shop is very busy</h1>
      <p className="mt-4 font-body text-[16px] leading-[1.7] text-gray-600">
        This page could not load just now. Please try again in a moment.
      </p>
      <div className="mt-8 flex gap-3">
        <button
          type="button"
          onClick={reset}
          className="rounded-full bg-green px-6 py-3 font-body text-sm font-semibold text-white hover:bg-darkgreen"
        >
          Try again
        </button>
        <Link href="/" className="rounded-full border border-darkgreen px-6 py-3 font-body text-sm font-semibold text-darkgreen">
          Home
        </Link>
      </div>
    </main>
  );
}
