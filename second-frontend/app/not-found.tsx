import type { Metadata } from "next";
import Link from "next/link";
import { StatusPage } from "@/components/layout/StatusPage";

export const metadata: Metadata = { title: "Not found", robots: { index: false, follow: false } };

export default function NotFound() {
  return (
    <StatusPage
      kicker="// 404"
      title={
        <>
          Off the <em>map.</em>
        </>
      }
    >
      <p>There&apos;s nothing at this address. The piece may have moved, or the link has a typo.</p>
      <div className="st-actions">
        <Link className="btn btn-primary" href="/shop">
          Shop the gear
        </Link>
        <Link className="btn btn-outline" href="/">
          Home
        </Link>
      </div>
    </StatusPage>
  );
}
