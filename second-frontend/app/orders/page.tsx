import { redirect } from "next/navigation";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { OrdersList } from "@/components/orders/OrdersList";
import { getAccessToken, serverGet } from "@/lib/server/session";
import type { OrderSummaryResponse, Page } from "@/lib/api";
import "@/components/service/service.css";

export const dynamic = "force-dynamic";
export const metadata = { title: "My orders", robots: { index: false, follow: false } };

export default async function OrdersPage() {
  const token = await getAccessToken();
  if (!token) redirect("/login?next=/orders");

  const page = await serverGet<Page<OrderSummaryResponse>>("/api/orders?page=0&size=50&sort=createdAt,desc");
  const orders = page?.content ?? [];

  return (
    <>
      <div className="lg:hidden">
        <Shell>
          <OrdersList orders={orders} />
        </Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        <OrdersList orders={orders} />
        <DesktopFooter />
      </div>
    </>
  );
}
