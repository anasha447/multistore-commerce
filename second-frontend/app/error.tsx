"use client";

// Shown when a page cannot be built because the shop is busy or unreachable (ADR-0016, third amendment). A product
// that cannot be loaded right now is not "not found": lib/server/product.ts throws, and the shopper lands here.
import Link from "next/link";
import { StatusPage } from "@/components/layout/StatusPage";

export default function ErrorPage({ reset }: { error: Error & { digest?: string }; reset: () => void }) {
  return (
    <StatusPage
      kicker="// Hold on"
      title={
        <>
          Strong <em>headwind.</em>
        </>
      }
    >
      <p>This page couldn&apos;t load just now: the shop is very busy. Please try again in a moment.</p>
      <div className="st-actions">
        <button type="button" className="btn btn-primary" onClick={reset}>
          Try again
        </button>
        <Link className="btn btn-outline" href="/">
          Home
        </Link>
      </div>
    </StatusPage>
  );
}
