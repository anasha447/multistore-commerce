import { notFound, redirect } from "next/navigation";
import Link from "next/link";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { CancelOrderButton } from "@/components/orders/CancelOrderButton";
import {
  CancelledNotice,
  OrderLines,
  OrderTotals,
  ServiceHead,
  StatusBadge,
  StatusSteps,
  formatOrderDate,
} from "@/components/service/OrderParts";
import { getAccessToken, serverGet } from "@/lib/server/session";
import type { OrderResponse } from "@/lib/api";
import { upiPayee } from "@/lib/server/upi";
import { UpiPay } from "@/components/payment/UpiPay";
import { awaitsUpi, paymentMethodLabel } from "@/lib/utils/payment";
import type { UpiPayee } from "@/lib/upi";
import "@/components/service/service.css";

export const dynamic = "force-dynamic";

const PAYMENT: Record<string, string> = { PENDING: "Waiting", COMPLETED: "Paid", FAILED: "Failed", REFUNDED: "Refunded" };
const titleCase = (s: string) => s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, " ");

function address(json: string): string {
  try {
    const a = JSON.parse(json);
    return [a.recipientName, a.line1, a.line2, [a.city, a.state, a.postalCode].filter(Boolean).join(", "), a.country, a.phone]
      .filter(Boolean)
      .join("\n");
  } catch {
    return json;
  }
}

export async function generateMetadata({ params }: { params: Promise<{ orderNumber: string }> }) {
  const { orderNumber } = await params;
  return { title: `Order ${orderNumber}`, robots: { index: false, follow: false } };
}

function Order({ order, upi }: { order: OrderResponse; upi: UpiPayee | null }) {
  const cancellable = order.status === "PENDING" || order.status === "PAID";
  return (
    <div className="sv">
      <ServiceHead kicker="My orders" title="Your order">
        <p className="sv-order-ref">
          Order number <b>{order.orderNumber}</b>
        </p>
        <div className="sv-order-top">
          <StatusBadge status={order.status} />
          <span className="sv-order-no">Placed {formatOrderDate(order.createdAt, true)}</span>
        </div>
      </ServiceHead>

      <CancelledNotice order={order} />

      {awaitsUpi(order) && upi && (
        <div className="sv-pay">
          <UpiPay payee={upi} total={order.total} orderNumber={order.orderNumber} />
        </div>
      )}

      <div className="sv-grid">
        <div>
          <section className="sv-card" aria-label="Where it is">
            <h2 className="sv-h2">Where it is</h2>
            <StatusSteps status={order.status} />
            {order.trackingNumber ? (
              <div className="sv-track-no">
                <div>
                  <small>Carrier tracking number</small>
                  <b>{order.trackingNumber}</b>
                </div>
              </div>
            ) : (
              order.status !== "CANCELLED" && <p className="sv-note">{"// The tracking number appears here once it ships"}</p>
            )}
          </section>
          <section className="sv-card" aria-label="Items">
            <h2 className="sv-h2">Items</h2>
            <OrderLines items={order.items} />
            <p className="sv-note">{"// Names and prices as they were when you ordered"}</p>
          </section>
        </div>

        <div className="sv-aside">
          <section className="sv-card" aria-label="Total">
            <h2 className="sv-h2">Total</h2>
            <OrderTotals order={order} />
          </section>
          <section className="sv-card" aria-label="Delivery and payment">
            <h2 className="sv-h2">Delivery</h2>
            <p className="sv-addr">{address(order.shippingAddress)}</p>
            <h2 className="sv-h2" style={{ marginTop: 22 }}>
              Payment
            </h2>
            <dl className="sv-kv">
              <div>
                <dt>Method</dt>
                <dd>{paymentMethodLabel(order.paymentMethod)}</dd>
              </div>
              <div>
                <dt>Status</dt>
                <dd>{PAYMENT[order.paymentStatus] ?? titleCase(order.paymentStatus)}</dd>
              </div>
              {order.transactionId && (
                <div>
                  <dt>Reference</dt>
                  <dd className="mono">{order.transactionId}</dd>
                </div>
              )}
            </dl>
          </section>
          {cancellable && (
            <div className="sv-actions">
              <CancelOrderButton orderId={order.id} />
            </div>
          )}
          <p className="sv-help">
            Something not right? <Link href="/contact">Message us</Link> with this order number.
          </p>
        </div>
      </div>
    </div>
  );
}

export default async function OrderDetailPage({ params }: { params: Promise<{ orderNumber: string }> }) {
  const { orderNumber } = await params;
  const token = await getAccessToken();
  if (!token) redirect(`/login?next=/orders/${orderNumber}`);

  const order = await serverGet<OrderResponse>(`/api/orders/by-number/${encodeURIComponent(orderNumber)}`);
  if (!order) notFound();
  const upi = upiPayee();

  return (
    <>
      <div className="lg:hidden">
        <Shell>
          <Order order={order} upi={upi} />
        </Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        <Order order={order} upi={upi} />
        <DesktopFooter />
      </div>
    </>
  );
}
