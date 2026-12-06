import type { ReactNode } from "react";
import { TopBar } from "@/components/layout/TopBar";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import "./status.css";

/** A whole page that only says one thing: not found, or the shop is busy. The bar above it differs between a phone
 *  and a computer; the message is rendered once. */
export function StatusPage({ kicker, title, children }: { kicker: string; title: ReactNode; children: ReactNode }) {
  return (
    <div className="st-page">
      <div className="lg:hidden">
        <TopBar />
      </div>
      <div className="hidden lg:block">
        <DesktopHeader />
      </div>
      <main className="st">
        <span className="st-mark" aria-hidden="true" />
        <span className="st-kicker">{kicker}</span>
        <h1 className="st-title">{title}</h1>
        {children}
      </main>
    </div>
  );
}
