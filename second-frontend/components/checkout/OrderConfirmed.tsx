"use client";

// The page after an order. It reads what the checkout left in sessionStorage (this tab only): who ordered, where it
// goes, the lines and the money. Opened without that (a shared link, another tab) it shows the order number from the URL
// and how to track it, and nothing else: an order number alone proves nothing, so nothing about the order is fetched.
// A UPI order shows how to pay it first (ADR-0021): the QR code carries the total the server answered with.

import { useMemo, useSyncExternalStore } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { PLACED_KEY, type PlacedSnapshot } from "@/components/checkout/CheckoutView";
import { formatMoney } from "@/lib/utils/money";
import { UpiPay } from "@/components/payment/UpiPay";
import type { UpiPayee } from "@/lib/upi";

const noSubscribe = () => () => {};
function readRaw(): string | null {
  try {
    return sessionStorage.getItem(PLACED_KEY);
  } catch {
    return null;
  }
}

export function OrderConfirmed({ upi }: { upi: UpiPayee | null }) {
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
  const payByUpi = placed?.paymentMethod === "UPI";

  return (
    <div className="cko-done">
      <div className="cko-done-mark" aria-hidden="true" />
      <span className="cko-done-kicker">{payByUpi ? "// Order placed: waiting for payment" : "// Order placed"}</span>
      <h1>{payByUpi ? <>One last <em>step.</em></> : <>You&apos;re <em>in.</em></>}</h1>
      <p className="cko-done-no">
        Order <b>{orderNumber}</b>
      </p>

      {payByUpi && placed && (
        <div className="cko-done-pay">
          {upi ? (
            <UpiPay payee={upi} total={placed.total} orderNumber={orderNumber} />
          ) : (
            <p className="cko-note">UPI payment details are not available right now. Message us with your order number and we&apos;ll help you pay.</p>
          )}
        </div>
      )}

      <p>
        {payByUpi ? (
          <>The email with your order links back here: you can pay from {guest ? "the track page" : "your order"} any time in the next 24 hours.</>
        ) : guest ? (
          <>Your confirmation is on its way by email. Keep your order number: with it and your email you can track the order any time.</>
        ) : (
          <>Your confirmation is on its way by email, and the order is in your account.</>
        )}
      </p>

      {placed?.address && (
        <div className="cko-done-details">
          <section className="cko-done-card" aria-labelledby="cko-done-customer">
            <h2 id="cko-done-customer">Customer</h2>
            <dl className="cko-done-rows">
              <div>
                <dt>Name</dt>
                <dd>{placed.name}</dd>
              </div>
              {placed.email && (
                <div>
                  <dt>Email</dt>
                  <dd>{placed.email}</dd>
                </div>
              )}
              <div>
                <dt>Phone</dt>
                <dd>{placed.phone}</dd>
              </div>
            </dl>
          </section>

          <section className="cko-done-card" aria-labelledby="cko-done-ship">
            <h2 id="cko-done-ship">Delivering to</h2>
            <address className="cko-done-addr">
              {placed.name}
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

          {placed.lines?.length > 0 && (
            <section className="cko-done-card is-wide" aria-labelledby="cko-done-items">
              <h2 id="cko-done-items">Your order</h2>
              <ul className="cko-done-lines">
                {placed.lines.map((l) => (
                  <li key={l.sku}>
                    <span>
                      {l.name}
                      <small>
                        {l.sku} · Qty {l.quantity}
                      </small>
                    </span>
                    <b>{formatMoney(l.lineTotal)}</b>
                  </li>
                ))}
              </ul>
              <dl className="cko-done-totals">
                <div>
                  <dt>Subtotal</dt>
                  <dd>{formatMoney(placed.subtotal)}</dd>
                </div>
                {placed.discount > 0 && (
                  <div>
                    <dt>Discount</dt>
                    <dd>−{formatMoney(placed.discount)}</dd>
                  </div>
                )}
                <div>
                  <dt>Delivery</dt>
                  <dd>Free</dd>
                </div>
                <div className="is-total">
                  <dt>{payByUpi ? "To pay by UPI" : "To pay on delivery"}</dt>
                  <dd>{formatMoney(placed.total)}</dd>
                </div>
              </dl>
            </section>
          )}
        </div>
      )}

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
