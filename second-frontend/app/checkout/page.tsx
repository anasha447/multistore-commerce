import type { Metadata } from "next";
import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { TopBar } from "@/components/layout/TopBar";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { CheckoutView } from "@/components/checkout/CheckoutView";
import { ACCESS_COOKIE, REFRESH_COOKIE } from "@/lib/session/cookies";
import { getCurrentUser, serverGet } from "@/lib/server/session";
import { upiPayee } from "@/lib/server/upi";
import type { CartResponse } from "@/lib/api";
import "@/components/checkout/checkout.css";

// Rendered per request and never cached (a dynamic page is sent with Cache-Control: no-store), so a filled
// checkout is not brought back from the back/forward cache. The form is rendered once; only the bar above it
// differs between a phone and a computer. No footer: nothing should pull the shopper away mid-order.
export const dynamic = "force-dynamic";
export const metadata: Metadata = {
  title: "Checkout",
  robots: { index: false, follow: false },
};

export default async function CheckoutPage({ searchParams }: { searchParams: Promise<{ coupon?: string }> }) {
  const { coupon } = await searchParams;
  const initialCoupon = coupon && coupon.trim() ? coupon.trim().slice(0, 64) : null;

  const jar = await cookies();
  const authed = jar.has(ACCESS_COOKIE) || jar.has(REFRESH_COOKIE);
  const user = authed ? await getCurrentUser() : null;

  // Signed in: an empty server cart never reaches the form. (A guest's basket lives in the browser, so the
  // checkout applies the same rule there.)
  if (user) {
    const cart = await serverGet<CartResponse>("/api/cart");
    if (cart && cart.items.length === 0) redirect("/cart");
  }
  const userInfo = user ? { email: user.email, fullName: `${user.firstName} ${user.lastName}`.trim() } : null;

  return (
    <div className="cko-page">
      <div className="cko-bar-phone lg:hidden">
        <TopBar />
      </div>
      <div className="hidden lg:block">
        <DesktopHeader />
      </div>
      <main>
        <CheckoutView user={userInfo} initialCoupon={initialCoupon} guest={!user} upiReady={upiPayee() !== null} />
      </main>
    </div>
  );
}
