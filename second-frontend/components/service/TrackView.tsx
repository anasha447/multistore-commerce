"use client";

// Track an order without an account: the order number and the email it was placed with. The answer shows where the
// order is, its lines and its total, the same way the order page shows them (no address: that stays in the account).
// A UPI order not yet paid shows how to pay it (ADR-0021). The page (app/track) passes the store's UPI payee in.
// Until it ships, the same number and email let the guest cancel it; the page then says what happens to the money.
import { Suspense, useId, useState } from "react";
import { useSearchParams } from "next/navigation";
import Link from "next/link";
import { Shell } from "@/components/layout/Shell";
import { DesktopHeader } from "@/components/layout/DesktopHeader";
import { DesktopFooter } from "@/components/layout/DesktopFooter";
import { CancelledNotice, OrderLines, OrderTotals, ServiceHead, StatusBadge, StatusSteps, formatOrderDate } from "@/components/service/OrderParts";
import { api, ApiError } from "@/lib/api";
import type { OrderResponse } from "@/lib/api";
import { UpiPay } from "@/components/payment/UpiPay";
import type { UpiPayee } from "@/lib/upi";
import { awaitsUpi } from "@/lib/utils/payment";
import { CancelOrderButton } from "@/components/orders/CancelOrderButton";
import "@/components/service/service.css";

type Found = { order: OrderResponse; email: string };

function Result({ found, upi, onCancelled }: { found: Found; upi: UpiPayee | null; onCancelled: (order: OrderResponse) => void }) {
  const { order, email } = found;
  const cancellable = order.status === "PENDING" || order.status === "PAID";
  return (
    <>
      <div style={{ marginTop: 24 }} aria-live="polite">
        <CancelledNotice order={order} />
      </div>
      {awaitsUpi(order) && upi && (
        <div className="sv-pay" style={{ marginTop: 24 }}>
          <UpiPay payee={upi} total={order.total} orderNumber={order.orderNumber} />
        </div>
      )}
      <div className="sv-grid" style={{ marginTop: 24 }}>
        <div>
          <section className="sv-card" aria-label="Where it is">
            <div className="sv-order-top" style={{ marginTop: 0, marginBottom: 20 }}>
              <span className="sv-order-ref">
                Order number <b>{order.orderNumber}</b>
              </span>
              <StatusBadge status={order.status} />
              <span className="sv-order-no">Placed {formatOrderDate(order.createdAt, true)}</span>
            </div>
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
          </section>
        </div>
        <div className="sv-aside">
          <section className="sv-card" aria-label="Total">
            <h2 className="sv-h2">Total</h2>
            <OrderTotals order={order} />
          </section>
          {cancellable && (
            <div className="sv-actions">
              <CancelOrderButton orderNumber={order.orderNumber} email={email} onCancelled={onCancelled} />
            </div>
          )}
          <p className="sv-help">
            Something not right? <Link href="/contact">Message us</Link> with this order number.
          </p>
        </div>
      </div>
    </>
  );
}

function Track({ upi }: { upi: UpiPayee | null }) {
  const id = useId();
  const params = useSearchParams();
  const [number, setNumber] = useState(params.get("number") ?? "");
  const [email, setEmail] = useState("");
  const [found, setFound] = useState<Found | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setFound(null);
    if (!number.trim() || !email.trim()) return setError("Enter both your order number and the email you ordered with.");
    setLoading(true);
    try {
      setFound({ order: await api.orders.track(number.trim(), email.trim()), email: email.trim() });
    } catch (err) {
      setError(
        err instanceof ApiError && err.status === 404
          ? "No order matches that number and email. Check both and try again."
          : "Couldn't look that up right now. Please try again.",
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="sv">
      <ServiceHead kicker="Track an order" title="Where's my gear?" lede="Your order number is in the confirmation email. No account needed." />

      <section className="sv-card" aria-label="Find your order">
        <form className="sv-form" onSubmit={submit} noValidate>
          <div className="sv-form-row">
            <label className="sv-field" htmlFor={`${id}-number`}>
              <span>Order number</span>
              <input
                id={`${id}-number`}
                className="mono"
                value={number}
                onChange={(e) => setNumber(e.target.value)}
                autoComplete="off"
                spellCheck={false}
                maxLength={40}
              />
            </label>
            <label className="sv-field" htmlFor={`${id}-email`}>
              <span>Email you ordered with</span>
              <input id={`${id}-email`} type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" maxLength={254} />
            </label>
          </div>
          {error && (
            <p className="sv-error" role="alert">
              {error}
            </p>
          )}
          <div>
            <button className="btn btn-primary" type="submit" disabled={loading} style={{ minWidth: 180 }}>
              {loading ? "Looking…" : "Track order"}
            </button>
          </div>
        </form>
      </section>

      {found && <Result found={found} upi={upi} onCancelled={(order) => setFound({ ...found, order })} />}

      <p className="sv-help">
        Have an account? <Link href="/orders">See all your orders</Link>.
      </p>
    </div>
  );
}

export function TrackView({ upi }: { upi: UpiPayee | null }) {
  const inner = (
    <Suspense fallback={<div className="sv" aria-busy="true" />}>
      <Track upi={upi} />
    </Suspense>
  );
  return (
    <>
      <div className="lg:hidden">
        <Shell>{inner}</Shell>
      </div>
      <div className="dk hidden lg:block">
        <DesktopHeader />
        {inner}
        <DesktopFooter />
      </div>
    </>
  );
}
