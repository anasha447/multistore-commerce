import type { Metadata } from "next";
import { Suspense } from "react";
import { TopBar } from "@/components/layout/TopBar";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { OrderConfirmed } from "@/components/checkout/OrderConfirmed";
import { upiPayee } from "@/lib/server/upi";
import "@/components/checkout/checkout.css";

// The checkout replaces its own history entry with this page, so Back from here goes to where the shopper was
// before the checkout, never to a filled form that could be sent again.
export const dynamic = "force-dynamic";
export const metadata: Metadata = {
  title: "Order placed",
  robots: { index: false, follow: false },
};

export default function OrderConfirmedPage() {
  return (
    <div className="cko-page">
      <div className="cko-bar-phone lg:hidden">
        <TopBar />
      </div>
      <div className="hidden lg:block">
        <DesktopHeader />
      </div>
      <main>
        <Suspense fallback={null}>
          <OrderConfirmed upi={upiPayee()} />
        </Suspense>
      </main>
      <div className="hidden lg:block">
        <DesktopFooter />
      </div>
    </div>
  );
}
