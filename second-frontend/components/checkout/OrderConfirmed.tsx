"use client";

// The page after an order. It reads what the checkout left in sessionStorage (this tab only) for the email, the
// total and the discount. Opened without that (a shared link, another tab) it shows the order number from the URL
// and how to track it, and nothing else: an order number alone proves nothing, so nothing about the order is fetched.

import { useMemo, useSyncExternalStore } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { PLACED_KEY, type PlacedSnapshot } from "@/components/checkout/CheckoutView";
import { formatMoney } from "@/lib/utils/money";

const noSubscribe = () => () => {};
function readRaw(): string | null {
  try {
    return sessionStorage.getItem(PLACED_KEY);
  } catch {
    return null;
  }
}

export function OrderConfirmed() {
  const params = useSearchParams();
  const raw = params.get("number");
  const orderNumber = raw && /^[A-Z0-9-]{4,40}$/.test(raw) ? raw : null;
  // through useSyncExternalStore so the server render (no storage) and the first client render agree
  const stored = useSyncExternalStore(noSubscribe, readRaw, () => null);
  const placed = useMemo<PlacedSnapshot | null>(() => {
    if (!stored || !orderNumber) return null;
    try {
      const p = JSON.parse(stored) as PlacedSnapshot;
      return p.orderNumber === orderNumber ? p : null;
    } catch {
      return null;
    }
  }, [stored, orderNumber]);

  if (!orderNumber) {
    return (
      <div className="cko-done">
        <h1>Nothing to confirm here</h1>
        <p>Looking for an order? Track it with its number and the email you ordered with.</p>
        <div className="cko-done-actions">
          <Link className="btn btn-primary" href="/track">
            Track an order
          </Link>
        </div>
      </div>
    );
  }

  const guest = placed?.guest ?? true;
  const trackHref = guest ? `/track?number=${encodeURIComponent(orderNumber)}` : `/orders/${encodeURIComponent(orderNumber)}`;

  return (
    <div className="cko-done">
      <div className="cko-done-mark" aria-hidden="true" />
      <span className="cko-done-kicker">{"// Order placed"}</span>
      <h1>
        You&apos;re <em>in.</em>
      </h1>
      <p className="cko-done-no">
        Order <b>{orderNumber}</b>
      </p>

      {placed && (
        <dl className="cko-done-sum">
          <div>
            <dt>Items</dt>
            <dd>{placed.items}</dd>
          </div>
          {placed.discount > 0 && (
            <div>
              <dt>Saved</dt>
              <dd>{formatMoney(placed.discount)}</dd>
            </div>
          )}
          <div>
            <dt>To pay on delivery</dt>
            <dd className="is-total">{formatMoney(placed.total)}</dd>
          </div>
        </dl>
      )}

      <p>
        {guest ? (
          placed?.email ? (
            <>
              Your confirmation is on its way to <strong>{placed.email}</strong>. Keep your order number: with it and your email
              you can track the order any time.
            </>
          ) : (
            <>Your confirmation is on its way by email. Keep your order number to track the order.</>
          )
        ) : (
          <>Your confirmation is on its way by email, and the order is in your account.</>
        )}
      </p>

      <ol className="cko-done-next">
        <li>
          <b>We pack it</b> and email you when it ships.
        </li>
        <li>
          <b>It rides to you.</b> Delivery is free.
        </li>
        <li>
          <b>You pay on delivery.</b> Nothing has been charged.
        </li>
      </ol>

      <div className="cko-done-actions">
        <Link className="btn btn-outline" href={trackHref}>
          {guest ? "Track order" : "View order"}
        </Link>
        <Link className="btn btn-primary" href="/shop">
          Keep shopping
        </Link>
      </div>
    </div>
  );
}
