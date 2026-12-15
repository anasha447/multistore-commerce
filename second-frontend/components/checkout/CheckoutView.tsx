"use client";

// The checkout, for guests and signed-in riders alike, rendered once and laid out by CSS (checkout.css) for a phone,
// a tablet and a computer. It reads the basket from the cart context.
//
// What it guards against, in the order a shopper meets it:
//  - Arrival: the basket is priced again by the server. A line that is gone, over stock or over the per-line limit,
//    and a price that moved since the cart, are listed above the form with one button to fix the basket. Ordering
//    waits until the basket is fixed. An empty basket goes back to /cart.
//  - An earlier attempt that never got an answer (the shopper left or lost the connection while the order was
//    being sent): the page says an order may already exist and links to it. Sending again is safe, see below.
//  - Idempotency: one key per checkout visit (lib/checkout/idempotency). A double click, a retry, a reload or a
//    return to the page reuses it, so the server answers with the first order instead of placing a second one.
//    Once a request is sent the key never changes; a basket changed after that is refused by the server (422).
//  - Coupon: a preview from the server (it never uses up the coupon). It is checked again whenever the subtotal
//    changes, so the total shown is always the one that will be charged; the server checks it a last time.
//  - Sending: one request at a time, a leave-page warning only while it is in flight, and a 20 s limit after which
//    the shopper is told to check their orders (the order may exist; trying again cannot make a second one).
//  - Payment: cash on delivery, and UPI when the server lists it and this storefront has a UPI ID (ADR-0021). A UPI
//    order is paid from the confirmation page, which shows the QR code. Gateway payment is phase 2 and never offered.
//  - Success: the confirmation page replaces this one in history, so Back never returns to a filled form.
//  - The form survives a reload or a sign-in halfway (sessionStorage, this tab only); a guest's email is not kept.

/* eslint-disable @next/next/no-img-element */
import { useCallback, useEffect, useId, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { useCart, clearGuestCart, CART_PLACEHOLDER } from "@/components/cart/CartContext";
import { cartFingerprint, useCheckoutKey } from "@/lib/checkout/idempotency";
import {
  MAX_LENGTH,
  MAX_LINE_QUANTITY,
  normalisePhone,
  validateCheckout,
  type CheckoutFields,
  type FieldErrors,
} from "@/lib/checkout/validation";
import { INDIAN_STATES_AND_UTS } from "@/lib/constants/indianStates";
import { isOwnForm } from "@/lib/session/signOut";
import { formatMoney } from "@/lib/utils/money";

const SUBMIT_TIMEOUT_MS = 20_000;
const FORM_KEY = "checkout:form";
/** What the confirmation page may show about the order just placed (this tab only). */
export const PLACED_KEY = "checkout:placed";

export interface PlacedSnapshot {
  orderNumber: string;
  guest: boolean;
  email: string | null;
  /** Who it goes to and where, as sent with the order. */
  name: string;
  phone: string;
  address: { line1: string; line2: string | null; city: string; state: string; postalCode: string; country: string };
  lines: { name: string; sku: string; quantity: number; lineTotal: number }[];
  subtotal: number;
  total: number;
  discount: number;
  items: number;
  paymentMethod: CheckoutMethod;
}

/** The ways to pay this checkout can offer. */
export type CheckoutMethod = "COD" | "UPI";

const METHODS: { method: CheckoutMethod; title: string; sub: string }[] = [
  { method: "UPI", title: "UPI", sub: "Google Pay, PhonePe, Paytm or any UPI app. Scan the QR code on the next page." },
  { method: "COD", title: "Cash on delivery", sub: "Pay when it arrives. Nothing is charged now." },
];

type FormState = CheckoutFields & { line2: string };
const EMPTY_FORM: FormState = { email: "", phone: "", fullName: "", line1: "", line2: "", city: "", region: "", postalCode: "" };

function restoreForm(user: { email: string; fullName: string } | null): FormState {
  let saved: Partial<FormState> = {};
  try {
    saved = JSON.parse(sessionStorage.getItem(FORM_KEY) || "{}") as Partial<FormState>;
  } catch {
    /* unreadable: start empty */
  }
  if (!isOwnForm(saved, user?.email ?? null)) saved = {};
  return { ...EMPTY_FORM, ...saved, email: user?.email ?? "", fullName: saved.fullName || user?.fullName || "" };
}

interface Issue {
  variantId: number;
  name: string;
  kind: "unavailable" | "stock" | "limit" | "price";
  detail: string;
  /** The quantity that fixes it (0 removes the line). None for a price that moved. */
  fixTo?: number;
}

interface Applied {
  code: string;
  discount: number;
  /** The subtotal the discount was worked out for. */
  forSubtotal: number;
}

interface Problem {
  text: string;
  signIn?: boolean;
  checkOrders?: boolean;
  /** About the fields: cleared as soon as the shopper edits one. */
  fields?: boolean;
}

const pad = (n: number) => String(n).padStart(2, "0");

/** How the server starts its answer when it refuses the coupon of an order; the reason follows. */
const COUPON_REFUSED = "Coupon not applicable: ";

export function CheckoutView({
  user,
  initialCoupon,
  guest,
  upiReady,
}: {
  user: { email: string; fullName: string } | null;
  initialCoupon: string | null;
  guest: boolean;
  /** This storefront has a UPI ID to show (ADR-0021). */
  upiReady: boolean;
}) {
  const router = useRouter();
  const ids = useId();
  const { cart, images, subtotal, count, refresh, setQty } = useCart();
  const checkoutKey = useCheckoutKey();

  const [form, setForm] = useState<FormState>(() =>
    typeof window === "undefined" ? { ...EMPTY_FORM, email: user?.email ?? "", fullName: user?.fullName ?? "" } : restoreForm(user),
  );
  const [touched, setTouched] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const inFlight = useRef(false);
  // Set once the order is placed: the basket is then empty on purpose, and the empty-basket guard must not
  // send the shopper to /cart instead of the confirmation page.
  const placed = useRef(false);
  const [problem, setProblem] = useState<Problem | null>(null);

  // ── Arrival: price the basket again ──────────────────────────────────────────────────────────────────────────
  const [revalidated, setRevalidated] = useState(false);
  const firstPrices = useRef<Map<number, number> | null>(null);
  const [priceNotes, setPriceNotes] = useState<Issue[]>([]);

  useEffect(() => {
    // The basket shown on arrival may be what the cart page last fetched: keep its prices to compare.
    if (cart && !firstPrices.current) firstPrices.current = new Map(cart.items.map((i) => [i.productVariantId, i.unitPrice]));
  }, [cart]);

  useEffect(() => {
    let cancelled = false;
    void refresh().finally(() => {
      if (!cancelled) setRevalidated(true);
    });
    return () => {
      cancelled = true;
    };
    // on arrival only
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (!revalidated || !cart || !firstPrices.current) return;
    const notes: Issue[] = [];
    for (const i of cart.items) {
      const before = firstPrices.current.get(i.productVariantId);
      if (before !== undefined && Math.abs(before - i.unitPrice) >= 0.005) {
        notes.push({
          variantId: i.productVariantId,
          name: i.productName,
          kind: "price",
          detail: `is now ${formatMoney(i.unitPrice)} (was ${formatMoney(before)})`,
        });
      }
    }
    setPriceNotes(notes);
  }, [revalidated, cart]);

  const items = useMemo(() => cart?.items ?? [], [cart]);
  const issues = useMemo<Issue[]>(() => {
    const out: Issue[] = [];
    for (const i of items) {
      if (!i.available) {
        out.push({ variantId: i.productVariantId, name: i.productName, kind: "unavailable", detail: "is no longer available", fixTo: 0 });
      } else if (i.quantity > i.stockQuantity) {
        out.push({
          variantId: i.productVariantId,
          name: i.productName,
          kind: "stock",
          detail: i.stockQuantity > 0 ? `has only ${i.stockQuantity} left` : "is out of stock",
          fixTo: Math.max(0, i.stockQuantity),
        });
      } else if (i.quantity > MAX_LINE_QUANTITY) {
        out.push({ variantId: i.productVariantId, name: i.productName, kind: "limit", detail: `is limited to ${MAX_LINE_QUANTITY} per order`, fixTo: MAX_LINE_QUANTITY });
      }
    }
    return out;
  }, [items]);

  const empty = revalidated && cart !== null && items.length === 0;
  useEffect(() => {
    if (empty && !placed.current) router.replace("/cart");
  }, [empty, router]);

  // ── The form survives a reload (never a guest's email) ───────────────────────────────────────────────────────
  useEffect(() => {
    try {
      const { email, ...rest } = form;
      sessionStorage.setItem(FORM_KEY, JSON.stringify(guest ? rest : { ...rest, email }));
    } catch {
      /* best effort */
    }
  }, [form, guest]);

  // ── Payment: what the server offers now, of cash on delivery and UPI (online gateways are phase 2) ─────────────
  const [offered, setOffered] = useState<CheckoutMethod[] | null>(null);
  const [chosen, setChosen] = useState<CheckoutMethod | null>(null);
  useEffect(() => {
    let cancelled = false;
    api.orders
      .paymentMethods()
      .then((r) => {
        if (cancelled) return;
        setOffered(METHODS.map((m) => m.method).filter((m) => r.methods.includes(m) && (m !== "UPI" || upiReady)));
      })
      .catch(() => {
        if (!cancelled) setOffered(["COD"]); // cash on delivery needs no provider: assume it, the server decides
      });
    return () => {
      cancelled = true;
    };
  }, [upiReady]);
  // nothing chosen yet, or a choice no longer offered: cash on delivery when there is, otherwise the first
  const method: CheckoutMethod | null =
    offered === null || offered.length === 0
      ? null
      : chosen && offered.includes(chosen)
        ? chosen
        : offered.includes("COD")
          ? "COD"
          : offered[0];
  const nothingOffered = offered !== null && offered.length === 0;

  // ── Leave-page warning, only while the order is being sent ───────────────────────────────────────────────────
  useEffect(() => {
    if (!submitting) return;
    const warn = (e: BeforeUnloadEvent) => e.preventDefault();
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [submitting]);

  // ── Coupon ───────────────────────────────────────────────────────────────────────────────────────────────────
  const [coupon, setCoupon] = useState(initialCoupon ?? "");
  const [applied, setApplied] = useState<Applied | null>(null);
  const [couponMsg, setCouponMsg] = useState<{ text: string; ok: boolean } | null>(null);
  const [couponBusy, setCouponBusy] = useState(false);
  const couponSeq = useRef(0);

  const checkCoupon = useCallback(async (raw: string, forSubtotal: number, quiet = false) => {
    const code = raw.trim().toUpperCase();
    if (!code) return;
    const seq = ++couponSeq.current;
    setCouponBusy(true);
    try {
      const r = await api.coupons.validate({ code, subtotal: forSubtotal });
      if (seq !== couponSeq.current) return; // a newer check is on its way
      if (r.valid) {
        setApplied({ code: r.code, discount: r.discountAmount, forSubtotal });
        setCouponMsg({ text: quiet ? `${r.code} updated for your basket.` : `${r.code} applied. You save ${formatMoney(r.discountAmount)}.`, ok: true });
      } else {
        setApplied(null);
        setCouponMsg({ text: r.message || "That code isn't valid for this order.", ok: false });
      }
    } catch {
      if (seq !== couponSeq.current) return;
      setApplied(null);
      setCouponMsg({ text: "Couldn't check that code. Try again.", ok: false });
    } finally {
      if (seq === couponSeq.current) setCouponBusy(false);
    }
  }, []);

  // a code that came from the cart page is applied as soon as the basket is priced
  const autoApplied = useRef(false);
  useEffect(() => {
    if (!revalidated || autoApplied.current || !initialCoupon || items.length === 0) return;
    autoApplied.current = true;
    void checkCoupon(initialCoupon, subtotal);
  }, [revalidated, initialCoupon, items.length, subtotal, checkCoupon]);

  // the basket changed under an applied coupon: work the discount out again for the new subtotal
  // (a request to the server, which answers later: the busy flag it sets first is part of that request)
  useEffect(() => {
    if (applied && Math.abs(applied.forSubtotal - subtotal) >= 0.005 && items.length > 0) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      void checkCoupon(applied.code, subtotal, true);
    }
  }, [applied, subtotal, items.length, checkCoupon]);

  const removeCoupon = () => {
    couponSeq.current++;
    setApplied(null);
    setCoupon("");
    setCouponMsg(null);
    setCouponBusy(false);
  };

  const fixBasket = async () => {
    for (const issue of issues) {
      if (issue.fixTo === undefined) continue;
      const line = items.find((i) => i.productVariantId === issue.variantId);
      if (line) await setQty(line.id, issue.fixTo).catch(() => undefined);
    }
    await refresh();
    setPriceNotes([]);
  };

  const discountReady = !applied || Math.abs(applied.forSubtotal - subtotal) < 0.005;
  const discount = applied && discountReady ? applied.discount : 0;
  const total = Math.max(0, subtotal - discount);

  // ── Place the order ──────────────────────────────────────────────────────────────────────────────────────────
  const placeOrder = useCallback(async () => {
    if (inFlight.current) return; // a second click or Enter while the first is in flight
    setProblem(null);
    setTouched(true);
    if (Object.keys(validateCheckout(form, guest)).length > 0) {
      setProblem({ text: "Please check the highlighted fields.", fields: true });
      return;
    }
    if (items.length === 0 || issues.length > 0) {
      setProblem({ text: "Please fix the items listed at the top before placing your order." });
      return;
    }
    if (couponBusy || !discountReady) {
      setProblem({ text: "One moment: we're still checking your coupon." });
      return;
    }
    if (!method) {
      setProblem({ text: nothingOffered ? "Payment is paused right now. Please try again later." : "One moment: payment options are loading." });
      return;
    }

    inFlight.current = true;
    setSubmitting(true);
    const lines = items.map((i) => ({ productVariantId: i.productVariantId, quantity: i.quantity }));
    const couponCode = applied?.code ?? null;
    const idemKey = checkoutKey.keyFor(cartFingerprint(lines, couponCode, method));
    checkoutKey.lock(); // from here the outcome may be unknown: this key must not change

    const shippingAddress = {
      recipientName: form.fullName.trim(),
      line1: form.line1.trim(),
      line2: form.line2.trim() || null,
      city: form.city.trim(),
      state: form.region,
      postalCode: form.postalCode.trim(),
      country: "India",
      phone: normalisePhone(form.phone),
    };
    const signal = AbortSignal.timeout(SUBMIT_TIMEOUT_MS);
    try {
      const order = guest
        ? await api.orders.guestCheckout(
            { guestEmail: form.email.trim(), items: lines, shippingAddress, paymentMethod: method, couponCode, shippingMethod: "Standard" },
            idemKey,
            signal,
          )
        : await api.orders.checkout({ shippingAddress, paymentMethod: method, couponCode, shippingMethod: "Standard" }, idemKey, signal);

      const snapshot: PlacedSnapshot = {
        orderNumber: order.orderNumber,
        guest,
        email: order.customerEmail ?? (guest ? form.email.trim() : null),
        name: order.customerName ?? shippingAddress.recipientName,
        phone: shippingAddress.phone,
        address: {
          line1: shippingAddress.line1,
          line2: shippingAddress.line2,
          city: shippingAddress.city,
          state: shippingAddress.state,
          postalCode: shippingAddress.postalCode,
          country: shippingAddress.country,
        },
        lines: order.items.map((i) => ({ name: i.productName, sku: i.sku, quantity: i.quantity, lineTotal: i.lineTotal })),
        subtotal: order.subtotal,
        total: order.total,
        discount: order.discountAmount ?? 0,
        items: count,
        paymentMethod: method,
      };
      try {
        sessionStorage.setItem(PLACED_KEY, JSON.stringify(snapshot));
        sessionStorage.removeItem(FORM_KEY);
      } catch {
        /* the confirmation page falls back to the order number alone */
      }
      checkoutKey.clear();
      placed.current = true;
      if (guest) clearGuestCart();
      void refresh();
      inFlight.current = false;
      setSubmitting(false);
      // replace, not push: Back must never land on a filled form that could be sent again
      router.replace(`/order-confirmed?number=${encodeURIComponent(order.orderNumber)}`);
      return;
    } catch (e) {
      if (e instanceof ApiError) {
        const code = e.body?.code;
        if (code === "REQUEST_IN_PROGRESS") {
          setProblem({ text: "Your order is still being placed. Give it a few seconds, then check your orders.", checkOrders: true });
        } else if (code === "IDEMPOTENCY_KEY_REUSED") {
          setProblem({
            text: "Your basket changed after an order attempt we couldn't confirm. Please check your orders before trying again.",
            checkOrders: true,
          });
        } else {
          checkoutKey.unlock(); // a definite "no order": the key may follow the basket again
          if (e.isConflict && e.message.startsWith(COUPON_REFUSED)) {
            const reason = e.message.slice(COUPON_REFUSED.length);
            setApplied(null);
            setCouponMsg({ text: reason, ok: false });
            setProblem({ text: `${reason}. The coupon is removed: check the new total and place the order again.` });
          } else if (e.isConflict) {
            setProblem({ text: "Something in your basket just changed. We've updated it above: review it and place the order again." });
            await refresh();
          } else if (e.isUnavailable) {
            setProblem({ text: "The store is briefly unavailable. Please try again in a moment." });
          } else if (e.isUnauthorized) {
            setProblem({ text: "Your session expired. Sign in again; your details will still be here.", signIn: true });
          } else if (e.status === 429) {
            setProblem({ text: "Too many attempts. Please wait a minute and try again." });
          } else {
            setProblem({ text: e.message || "Couldn't place your order. Please try again." });
          }
        }
      } else {
        // a timeout or a dropped connection: the order may exist. The key stays locked, so trying again is safe.
        setProblem({
          text: "We couldn't confirm your order in time. It may still have gone through: check your orders, or try again. It won't be placed twice.",
          checkOrders: true,
        });
      }
    }
    inFlight.current = false;
    setSubmitting(false);
  }, [form, guest, items, issues, couponBusy, discountReady, method, nothingOffered, applied, checkoutKey, count, refresh, router]);

  // ── Render ───────────────────────────────────────────────────────────────────────────────────────────────────
  if (revalidated && cart === null) {
    return (
      <div className="cko-wait" role="alert">
        <p>We couldn&apos;t load your basket. Check your connection and try again.</p>
        <div className="cko-done-actions">
          <button type="button" className="btn btn-primary" onClick={() => void refresh()}>
            Try again
          </button>
          <Link className="btn btn-outline" href="/cart">
            Back to cart
          </Link>
        </div>
      </div>
    );
  }
  if (!revalidated || cart === null || empty) {
    return (
      <div className="cko-wait" aria-busy="true">
        <p>{empty ? "Your cart is empty. Taking you back…" : "Checking your basket…"}</p>
      </div>
    );
  }

  const fieldErrors: FieldErrors = touched ? validateCheckout(form, guest) : {};
  const set = (k: keyof FormState) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
    setForm((f) => ({ ...f, [k]: e.target.value }));
    if (problem?.fields) setProblem(null);
  };
  const id = (k: string) => `${ids}-${k}`;
  const a11y = (k: keyof CheckoutFields) => ({
    id: id(k),
    "aria-invalid": Boolean(fieldErrors[k]) || undefined,
    "aria-describedby": fieldErrors[k] ? id(`${k}-err`) : undefined,
  });
  const err = (k: keyof CheckoutFields) =>
    fieldErrors[k] ? (
      <p id={id(`${k}-err`)} className="cko-field-err">
        {fieldErrors[k]}
      </p>
    ) : null;
  const notices = [...issues, ...priceNotes];
  const ordersHref = guest ? "/track" : "/orders";
  const blocked = submitting || issues.length > 0 || nothingOffered;

  return (
    <form
      className="cko"
      noValidate
      onSubmit={(e) => {
        e.preventDefault();
        void placeOrder();
      }}
    >
      <header className="cko-head">
        <h1>Checkout</h1>
        <span className="cko-meta">
          {pad(count)} item{count === 1 ? "" : "s"}
        </span>
      </header>

      {checkoutKey.unfinished && (
        <div className="cko-note" role="status">
          <p>
            <strong>Your last attempt didn&apos;t finish.</strong> An order may already have been placed.{" "}
            <Link href={ordersHref}>Check your orders</Link> first. If it isn&apos;t there, placing it again here is safe: it
            won&apos;t be placed twice.
          </p>
        </div>
      )}

      {notices.length > 0 && (
        <div className="cko-note" role="status">
          <p>
            <strong>Your basket changed since you last saw it</strong>
          </p>
          <ul>
            {notices.map((n) => (
              <li key={`${n.kind}-${n.variantId}`}>
                <b>{n.name}</b> {n.detail}
              </li>
            ))}
          </ul>
          {issues.length > 0 ? (
            <button type="button" className="btn btn-outline cko-note-btn" onClick={() => void fixBasket()} disabled={submitting}>
              Update my basket
            </button>
          ) : (
            <button type="button" className="cko-link" onClick={() => setPriceNotes([])}>
              Got it
            </button>
          )}
        </div>
      )}

      <div className="cko-grid">
        <div className="cko-main">
          <section className="cko-section" aria-labelledby={id("contact")}>
            <h2 id={id("contact")}>
              Contact <span className="cko-step">01 / 03</span>
            </h2>
            {guest && (
              <p className="cko-hint">
                Have an account? <Link href="/login?next=/checkout">Sign in</Link> and your basket comes with you.
              </p>
            )}
            <div className="cko-fields">
              <div className="cko-field cko-wide">
                <label htmlFor={id("email")}>Email</label>
                <input
                  {...a11y("email")}
                  className="text-input"
                  type="email"
                  value={form.email}
                  onChange={set("email")}
                  autoComplete="email"
                  maxLength={MAX_LENGTH.email}
                  readOnly={!guest}
                  aria-readonly={!guest || undefined}
                />
                {!guest && <p className="cko-hint">Your confirmation goes to your account email.</p>}
                {err("email")}
              </div>
              <div className="cko-field cko-wide">
                <label htmlFor={id("phone")}>Mobile number</label>
                <input
                  {...a11y("phone")}
                  className="text-input"
                  type="tel"
                  inputMode="tel"
                  value={form.phone}
                  onChange={set("phone")}
                  placeholder="98765 43210"
                  autoComplete="tel-national"
                  maxLength={MAX_LENGTH.phone}
                />
                {err("phone")}
              </div>
            </div>
          </section>

          <section className="cko-section" aria-labelledby={id("ship")}>
            <h2 id={id("ship")}>
              Delivery address <span className="cko-step">02 / 03</span>
            </h2>
            <div className="cko-fields">
              <div className="cko-field cko-wide">
                <label htmlFor={id("fullName")}>Full name</label>
                <input {...a11y("fullName")} className="text-input" value={form.fullName} onChange={set("fullName")} autoComplete="name" maxLength={MAX_LENGTH.fullName} />
                {err("fullName")}
              </div>
              <div className="cko-field cko-wide">
                <label htmlFor={id("line1")}>Street address</label>
                <input
                  {...a11y("line1")}
                  className="text-input"
                  value={form.line1}
                  onChange={set("line1")}
                  placeholder="House number, street, area"
                  autoComplete="address-line1"
                  maxLength={MAX_LENGTH.line1}
                />
                {err("line1")}
              </div>
              <div className="cko-field cko-wide">
                <label htmlFor={id("line2")}>Landmark, apartment (optional)</label>
                <input id={id("line2")} className="text-input" value={form.line2} onChange={set("line2")} autoComplete="address-line2" maxLength={MAX_LENGTH.line2} />
              </div>
              <div className="cko-field">
                <label htmlFor={id("city")}>City</label>
                <input {...a11y("city")} className="text-input" value={form.city} onChange={set("city")} autoComplete="address-level2" maxLength={MAX_LENGTH.city} />
                {err("city")}
              </div>
              <div className="cko-field">
                <label htmlFor={id("postalCode")}>PIN code</label>
                <input
                  {...a11y("postalCode")}
                  className="text-input"
                  inputMode="numeric"
                  value={form.postalCode}
                  onChange={set("postalCode")}
                  autoComplete="postal-code"
                  maxLength={6}
                />
                {err("postalCode")}
              </div>
              <div className="cko-field cko-wide">
                <label htmlFor={id("region")}>State</label>
                <div className="cko-select">
                  <select {...a11y("region")} className="text-input" value={form.region} onChange={set("region")} autoComplete="address-level1">
                    <option value="">Choose a state or union territory</option>
                    {INDIAN_STATES_AND_UTS.map((s) => (
                      <option key={s} value={s}>
                        {s}
                      </option>
                    ))}
                  </select>
                </div>
                {err("region")}
              </div>
              <p className="cko-hint cko-wide">We deliver within India.</p>
            </div>
          </section>

          <section className="cko-section" aria-labelledby={id("pay")}>
            <h2 id={id("pay")}>
              Payment <span className="cko-step">03 / 03</span>
            </h2>
            {offered === null ? (
              <p className="cko-hint">Loading payment options…</p>
            ) : nothingOffered ? (
              <p className="cko-field-err">Payment is paused right now. Please try again later.</p>
            ) : (
              <div className="cko-pay" role="radiogroup" aria-labelledby={id("pay")}>
                {METHODS.filter((m) => offered.includes(m.method)).map((m) => (
                  <label key={m.method} className={`opt-card${method === m.method ? " is-selected" : ""}`}>
                    <input
                      className="sr-only"
                      type="radio"
                      name={id("method")}
                      value={m.method}
                      checked={method === m.method}
                      disabled={submitting}
                      onChange={() => setChosen(m.method)}
                    />
                    <span className="radio" aria-hidden="true" />
                    <span className="opt-body">
                      <span className="opt-title">{m.title}</span>
                      <span className="opt-sub">{m.sub}</span>
                    </span>
                  </label>
                ))}
              </div>
            )}
          </section>
        </div>

        <aside className="cko-aside">
          <section className="summary cko-summary" aria-labelledby={id("sum")}>
            <h2 id={id("sum")}>Order summary</h2>
            <ul className="cko-items">
              {items.map((i) => (
                <li className="cko-item" key={i.id}>
                  <span className="cko-thumb">
                    <img src={images[i.productVariantId] ?? CART_PLACEHOLDER} alt="" width={48} height={56} loading="lazy" decoding="async" />
                    <span className="cko-qty" aria-hidden="true">
                      {i.quantity}
                    </span>
                  </span>
                  <span className="cko-item-name">
                    {i.productName}
                    <small>
                      {i.sku} · Qty {i.quantity}
                    </small>
                  </span>
                  <span className="cko-item-price">{i.available && i.lineTotal !== null ? formatMoney(i.lineTotal) : "Unavailable"}</span>
                </li>
              ))}
            </ul>

            <div className="cko-coupon">
              {applied ? (
                <div className="cko-coupon-on">
                  <span>
                    Coupon <b>{applied.code}</b>
                  </span>
                  <button type="button" className="cko-link" onClick={removeCoupon} disabled={submitting}>
                    Remove
                  </button>
                </div>
              ) : (
                <div className="coupon-row">
                  <input
                    className="text-input"
                    placeholder="Coupon code"
                    aria-label="Coupon code"
                    value={coupon}
                    maxLength={MAX_LENGTH.coupon}
                    onChange={(e) => setCoupon(e.target.value.toUpperCase())}
                    onKeyDown={(e) => {
                      if (e.key === "Enter") {
                        e.preventDefault(); // Enter here applies the coupon, never sends the order
                        void checkCoupon(coupon, subtotal);
                      }
                    }}
                  />
                  <button type="button" className="btn btn-outline" onClick={() => void checkCoupon(coupon, subtotal)} disabled={couponBusy || !coupon.trim() || submitting}>
                    {couponBusy ? "Checking…" : "Apply"}
                  </button>
                </div>
              )}
              {couponMsg && (
                <p className={couponMsg.ok ? "coupon-ok" : "auth-error"} role="status">
                  {couponMsg.text}
                </p>
              )}
            </div>

            <div className="summary-row">
              <span>Subtotal</span>
              <strong>{formatMoney(subtotal)}</strong>
            </div>
            <div className="summary-row">
              <span>Delivery</span>
              <strong>Free</strong>
            </div>
            {applied && (
              <div className="summary-row">
                <span>Discount</span>
                <strong>{discountReady ? `−${formatMoney(discount)}` : "Checking…"}</strong>
              </div>
            )}
            <div className="summary-row total">
              <span>Total</span>
              <span className="amount">{formatMoney(total)}</span>
            </div>
            <p className="cko-hint">
              Prices include all taxes. {method === "UPI" ? "You pay by UPI on the next page." : "You pay on delivery."}
            </p>
          </section>

          {problem && (
            <div className="cko-problem" role="alert">
              <p>{problem.text}</p>
              {problem.signIn && <Link href="/login?next=/checkout">Sign in</Link>}
              {problem.checkOrders && <Link href={ordersHref}>{guest ? "Track an order" : "Check your orders"}</Link>}
            </div>
          )}

          <div className="cko-place">
            <div className="cko-total-chip">
              <small>Total</small>
              <span>{formatMoney(total)}</span>
            </div>
            <button className="btn btn-primary" type="submit" disabled={blocked} aria-busy={submitting}>
              {submitting ? "Placing order…" : "Place order"}
            </button>
          </div>
          <p className="cko-hint cko-terms">
            By placing the order you agree to our <Link href="/privacy#privacy">privacy policy</Link>.
          </p>
        </aside>
      </div>
    </form>
  );
}
