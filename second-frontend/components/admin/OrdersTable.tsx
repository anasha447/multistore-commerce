"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { OrderStatus } from "@/lib/api";
import { StatusBadge } from "./ui";
import { formatMoney } from "@/lib/utils/money";
import { orderStatusLabel } from "@/lib/utils/orderStatus";
import type { OrderSummaryResponse } from "@/lib/api";

function shortDate(iso: string): string {
  const d = new Date(iso);
  return Number.isNaN(d.getTime())
    ? ""
    : d.toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric" });
}

// The order's next shipping step, as on the order page: one step at a time, the way the API allows
// (ADR-0016, ninth amendment). Placed → dispatched → in transit → delivered. A placed order is only moved from its
// own page, where its payment method and total are in view: a UPI order must be checked against the money first
// (ADR-0021), and this list does not know how an order is paid.
const NEXT: Partial<Record<OrderStatus, { to: OrderStatus; label: string }>> = {
  PAID: { to: "SHIPPED", label: "Mark in transit" },
  SHIPPED: { to: "DELIVERED", label: "Mark delivered" },
};

function ShippingStep({ order }: { order: OrderSummaryResponse }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const next = NEXT[order.status];

  const advance = async () => {
    if (!next) return;
    setBusy(true);
    setError(null);
    try {
      await api.orders.updateStatus(order.id, { status: next.to });
      router.refresh();
    } catch (e) {
      setError(
        e instanceof ApiError && e.isConflict ? "Not allowed in this order's current state." : "Could not update. Try again.",
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    // the row opens the order; this cell keeps its own clicks and keys
    <div className="ship-step" onClick={(e) => e.stopPropagation()} onKeyDown={(e) => e.stopPropagation()}>
      <StatusBadge value={order.shippingStatus} />
      {order.status === "PENDING" && (
        <Link className="btn btn-outline btn-sm" href={`/admin/orders/${encodeURIComponent(order.orderNumber)}`}>
          Review
        </Link>
      )}
      {next && (
        <button type="button" className="btn btn-outline btn-sm" disabled={busy} onClick={advance}>
          {busy ? "Saving…" : next.label}
        </button>
      )}
      {error && (
        <span className="ship-step-error" role="alert">
          {error}
        </span>
      )}
    </div>
  );
}

/** Admin orders table with keyboard-accessible clickable rows → order detail. */
export function OrdersTable({ orders }: { orders: OrderSummaryResponse[] }) {
  const router = useRouter();
  const open = (orderNumber: string) => router.push(`/admin/orders/${orderNumber}`);

  return (
    <div className="tbl-wrap">
      <table className="tbl">
        <thead>
          <tr>
            <th scope="col">Order</th>
            <th scope="col">Customer</th>
            <th scope="col">Status</th>
            <th scope="col">Payment</th>
            <th scope="col">Shipping</th>
            <th scope="col" className="num">Total</th>
            <th scope="col">Placed</th>
          </tr>
        </thead>
        <tbody>
          {orders.map((o) => (
            <tr
              key={o.id}
              className="is-link"
              tabIndex={0}
              role="link"
              aria-label={`Open order ${o.orderNumber}`}
              onClick={() => open(o.orderNumber)}
              onKeyDown={(e) => {
                if (e.key === "Enter") open(o.orderNumber);
              }}
            >
              <td className="id-cell">{o.orderNumber}</td>
              <td className="muted">{o.userId ? `Customer #${o.userId}` : "Guest"}</td>
              <td>
                <StatusBadge value={o.status} label={orderStatusLabel(o.status)} />
              </td>
              <td>
                <StatusBadge value={o.paymentStatus} />
              </td>
              <td>
                <ShippingStep order={o} />
              </td>
              <td className="num money">{formatMoney(o.total)}</td>
              <td className="muted">{shortDate(o.createdAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
