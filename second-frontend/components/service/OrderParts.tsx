// The pieces an order is shown with, shared by My orders, the order page and Track an order, so an order looks the
// same wherever a shopper meets it: its status as steps, its lines, and its money.
import type { OrderItem, OrderResponse, OrderStatus } from "@/lib/api";
import { formatMoney } from "@/lib/utils/money";
import { ORDER_JOURNEY, ORDER_STATUS_LABEL } from "@/lib/utils/orderStatus";

// The shopper sees four steps, the same names the console uses: Placed, Dispatched, In transit, Delivered.
export const STATUS_LABEL = ORDER_STATUS_LABEL;

const STATUS_CLASS: Record<OrderStatus, string> = {
  PENDING: "is-wait",
  PAID: "is-moving",
  SHIPPED: "is-moving",
  DELIVERED: "is-done",
  CANCELLED: "is-off",
};

export function StatusBadge({ status }: { status: OrderStatus }) {
  return <span className={`sv-badge ${STATUS_CLASS[status]}`}>{STATUS_LABEL[status]}</span>;
}

export function formatOrderDate(iso: string, long = false): string {
  const d = new Date(iso);
  return Number.isNaN(d.getTime())
    ? ""
    : d.toLocaleDateString("en-IN", { day: "numeric", month: long ? "long" : "short", year: "numeric" });
}

const RANK: Record<OrderStatus, number> = { PENDING: 0, PAID: 1, SHIPPED: 2, DELIVERED: 3, CANCELLED: -1 };
const STEPS = ORDER_JOURNEY.map((s) => ORDER_STATUS_LABEL[s]);

const Tick = () => (
  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d="M20 6 9 17l-5-5" />
  </svg>
);

/** The order's way from placed to delivered; a cancelled order shows where it stopped. */
export function StatusSteps({ status }: { status: OrderStatus }) {
  const steps =
    status === "CANCELLED"
      ? [
          { label: "Placed", state: "done" },
          { label: "Cancelled", state: "fail" },
        ]
      : // what has happened is done; the step it waits for next is "now"
        STEPS.map((label, i) => ({
          label,
          state: RANK[status] >= i ? "done" : RANK[status] + 1 === i ? "now" : "todo",
        }));
  return (
    <ol className="sv-steps" aria-label={`Order status: ${STATUS_LABEL[status]}`}>
      {steps.map((s) => (
        <li key={s.label} className={`sv-step is-${s.state}`} aria-current={s.state === "now" ? "step" : undefined}>
          <span className="sv-step-dot">{s.state === "done" ? <Tick /> : null}</span>
          <span className="sv-step-label">{s.label}</span>
        </li>
      ))}
    </ol>
  );
}

function sizeOf(sku: string): string | null {
  const m = sku.match(/-(XXS|XS|S|M|L|XL|XXL|XXXL)$/i);
  if (m) return `Size ${m[1].toUpperCase()}`;
  return /-OS$/i.test(sku) ? "One size" : null;
}

export function OrderLines({ items }: { items: OrderItem[] }) {
  return (
    <ul className="sv-lines">
      {items.map((item) => (
        <li key={item.id} className="sv-line">
          <span className="sv-line-name">{item.productName}</span>
          <span className="sv-line-meta">
            {[sizeOf(item.sku), `Qty ${item.quantity}`, `${formatMoney(item.unitPrice)} each`].filter(Boolean).join(" · ")}
          </span>
          <span className="sv-line-price">{formatMoney(item.lineTotal)}</span>
        </li>
      ))}
    </ul>
  );
}

export function OrderTotals({ order }: { order: Pick<OrderResponse, "subtotal" | "discountAmount" | "total" | "couponCode"> }) {
  return (
    <dl className="sv-totals">
      <div>
        <dt>Subtotal</dt>
        <dd>{formatMoney(order.subtotal)}</dd>
      </div>
      {order.discountAmount > 0 && (
        <div>
          <dt>Discount{order.couponCode ? ` (${order.couponCode})` : ""}</dt>
          <dd>−{formatMoney(order.discountAmount)}</dd>
        </div>
      )}
      <div>
        <dt>Shipping</dt>
        <dd>Free</dd>
      </div>
      <div className="is-total">
        <dt>Total</dt>
        <dd>{formatMoney(order.total)}</dd>
      </div>
    </dl>
  );
}

/** The heading every help and order page starts with. */
export function ServiceHead({ kicker, title, lede, children }: { kicker: string; title: React.ReactNode; lede?: React.ReactNode; children?: React.ReactNode }) {
  return (
    <header className="sv-head">
      <span className="sv-kicker">{kicker}</span>
      <h1 className="sv-title">{title}</h1>
      {lede && <p className="sv-lede">{lede}</p>}
      {children}
    </header>
  );
}

/** What a cancelled order means for the shopper's money: paid online, it comes back within 5–7 business days; cash on
 *  delivery (or never paid), nothing to wait for. */
export function CancelledNotice({ order }: { order: Pick<OrderResponse, "status" | "paymentStatus" | "total"> }) {
  if (order.status !== "CANCELLED") return null;
  return (
    <section className="sv-cancelled" role="status">
      <h2>Your order has been cancelled.</h2>
      {order.paymentStatus === "REFUNDED" && (
        <p>
          You paid {formatMoney(order.total)} online, so we will refund it to the way you paid within 5–7 business days.
        </p>
      )}
    </section>
  );
}
