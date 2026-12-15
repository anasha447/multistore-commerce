"use client";

// Order confirmation. Reads the snapshot the checkout left in sessionStorage (this tab only):
// who ordered, where it goes, the lines and the money; with no snapshot (a shared link, a new tab) it still shows
// the order number from the URL and the way to track it, and nothing else.

import { useMemo, useSyncExternalStore } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { PLACED_KEY } from "@/components/checkout/CheckoutView";
import { formatMoney } from "@/lib/utils/money";

interface Placed {
  orderNumber: string;
  guest: boolean;
  email: string | null;
  name?: string;
  phone?: string;
  address?: { line1: string; line2: string | null; city: string; state: string; postalCode: string; country: string };
  lines?: { name: string; sku: string; quantity: number; lineTotal: number }[];
  subtotal?: number;
  discount?: number;
  total: number;
}

const card = "rounded-2xl border border-darkgreen/10 bg-white p-5 text-left";
const label = "font-body text-xs font-bold uppercase tracking-widest text-green";

const noSubscribe = () => () => {};
/** The raw snapshot string (stable between renders), or null on the server. */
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
  // Read through useSyncExternalStore so the server render (no storage) and the first
  // client render agree, then the client fills in the snapshot without a hydration error.
  const stored = useSyncExternalStore(noSubscribe, readRaw, () => null);
  const placed = useMemo<Placed | null>(() => {
    if (!stored || !orderNumber) return null;
    try {
      const p = JSON.parse(stored) as Placed;
      return p.orderNumber === orderNumber ? p : null;
    } catch {
      return null;
    }
  }, [stored, orderNumber]);

  if (!orderNumber) {
    return (
      <div className="mx-auto flex max-w-lg flex-col items-center px-6 py-20 text-center">
        <h1 className="font-heading text-3xl font-bold text-darkgreen">Nothing to confirm here</h1>
        <p className="mt-3 text-gray-600">Looking for an order? Track it with its number and your email.</p>
        <Link href="/track" className="mt-8 rounded-full bg-green px-6 py-3 font-body font-bold text-white transition-colors hover:bg-orange">
          Track an order
        </Link>
      </div>
    );
  }

  const guest = placed?.guest ?? true;
  return (
    <div className="mx-auto flex max-w-3xl flex-col items-center px-6 py-16 text-center">
      <div className="mb-5 grid h-16 w-16 place-items-center rounded-full bg-green text-white">
        <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M20 6 9 17l-5-5" />
        </svg>
      </div>
      <h1 className="font-heading text-3xl font-bold text-darkgreen">Order placed</h1>
      <p className="mt-2 font-body text-lg font-bold tracking-wide text-green">Order number {orderNumber}</p>
      {placed && <p className="mt-1 font-body text-sm text-gray-500">Total {formatMoney(placed.total)}</p>}
      <p className="mt-3 text-gray-600">
        {guest ? (
          <>
            Thanks!{" "}
            {placed?.name ? (
              <>
                Your confirmation is on its way to <strong>{placed.name}</strong>.
              </>
            ) : (
              <>Your confirmation is on its way by email.</>
            )}{" "}
            Keep your order number — you can track it anytime.
          </>
        ) : (
          <>Your blend is getting ready. Track it anytime from your orders.</>
        )}
      </p>
      {placed?.address && (
        <div className="mt-10 grid w-full gap-4 sm:grid-cols-2">
          <section className={card} aria-labelledby="oc-customer">
            <h2 id="oc-customer" className={label}>
              Customer
            </h2>
            <dl className="mt-3 space-y-2 font-body text-darkgreen">
              <div>
                <dt className="text-xs text-gray-500">Name</dt>
                <dd className="break-words font-bold">{placed.name}</dd>
              </div>
              {placed.email && (
                <div>
                  <dt className="text-xs text-gray-500">Email</dt>
                  <dd className="break-words">{placed.email}</dd>
                </div>
              )}
              <div>
                <dt className="text-xs text-gray-500">Phone</dt>
                <dd>{placed.phone}</dd>
              </div>
            </dl>
          </section>

          <section className={card} aria-labelledby="oc-ship">
            <h2 id="oc-ship" className={label}>
              Shipping to
            </h2>
            <address className="mt-3 break-words font-body not-italic leading-relaxed text-darkgreen">
              <span className="font-bold">{placed.name}</span>
              <br />
              {placed.address.line1}
              {placed.address.line2 && (
                <>
                  <br />
                  {placed.address.line2}
                </>
              )}
              <br />
              {placed.address.city}, {placed.address.state} {placed.address.postalCode}
              <br />
              {placed.address.country}
            </address>
          </section>

          {placed.lines && placed.lines.length > 0 && (
            <section className={`${card} sm:col-span-2`} aria-labelledby="oc-items">
              <h2 id="oc-items" className={label}>
                Your order
              </h2>
              <ul className="mt-3 divide-y divide-darkgreen/10 font-body text-darkgreen">
                {placed.lines.map((l) => (
                  <li key={l.sku} className="flex items-baseline justify-between gap-4 py-3 first:pt-0">
                    <span className="min-w-0 break-words">
                      {l.name}
                      <span className="block text-xs text-gray-500">
                        {l.sku} · Qty {l.quantity}
                      </span>
                    </span>
                    <span className="whitespace-nowrap font-bold">{formatMoney(l.lineTotal)}</span>
                  </li>
                ))}
              </ul>
              <dl className="mt-3 space-y-1 border-t border-darkgreen/10 pt-3 font-body text-sm text-gray-600">
                {placed.subtotal !== undefined && (
                  <div className="flex justify-between">
                    <dt>Subtotal</dt>
                    <dd>{formatMoney(placed.subtotal)}</dd>
                  </div>
                )}
                {placed.discount !== undefined && placed.discount > 0 && (
                  <div className="flex justify-between">
                    <dt>Discount</dt>
                    <dd>−{formatMoney(placed.discount)}</dd>
                  </div>
                )}
                <div className="flex justify-between pt-2 text-base font-bold text-darkgreen">
                  <dt>Total</dt>
                  <dd>{formatMoney(placed.total)}</dd>
                </div>
              </dl>
            </section>
          )}
        </div>
      )}
      <div className="mt-10 flex flex-wrap justify-center gap-3">
        <Link
          href={guest ? `/track?number=${encodeURIComponent(orderNumber)}` : `/orders/${encodeURIComponent(orderNumber)}`}
          className="rounded-full border-2 border-darkgreen px-6 py-3 font-body font-bold text-darkgreen transition-colors hover:border-orange hover:text-orange"
        >
          {guest ? "Track order" : "View order"}
        </Link>
        <Link href="/shop" className="rounded-full bg-green px-6 py-3 font-body font-bold text-white transition-colors hover:bg-orange">
          Keep shopping
        </Link>
      </div>
    </div>
  );
}
