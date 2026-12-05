"use client";

// My orders: every order the account placed, newest first, filtered by where it stands.
import { useState } from "react";
import Link from "next/link";
import type { OrderStatus, OrderSummaryResponse } from "@/lib/api";
import { formatMoney } from "@/lib/utils/money";
import { ServiceHead, StatusBadge, formatOrderDate } from "@/components/service/OrderParts";

const FILTERS = [
  { key: "all", label: "All" },
  { key: "active", label: "On the way" },
  { key: "DELIVERED", label: "Delivered" },
  { key: "CANCELLED", label: "Cancelled" },
] as const;

type FilterKey = (typeof FILTERS)[number]["key"];

const ACTIVE: OrderStatus[] = ["PENDING", "PAID", "SHIPPED"];

const matches = (o: OrderSummaryResponse, f: FilterKey) =>
  f === "all" ? true : f === "active" ? ACTIVE.includes(o.status) : o.status === f;

export function OrdersList({ orders }: { orders: OrderSummaryResponse[] }) {
  const [filter, setFilter] = useState<FilterKey>("all");
  const visible = orders.filter((o) => matches(o, filter));

  return (
    <div className="sv sv-narrow">
      <ServiceHead
        kicker="Your account"
        title="My orders"
        lede={orders.length > 0 ? `${orders.length} order${orders.length === 1 ? "" : "s"}, newest first.` : undefined}
      />

      {orders.length === 0 ? (
        <div className="sv-empty">
          <span className="sv-empty-mark" aria-hidden="true" />
          <h2>No orders yet</h2>
          <p>When you order something, it shows up here with where it is.</p>
          <Link className="btn btn-primary" href="/shop">
            Shop the gear
          </Link>
        </div>
      ) : (
        <>
          <div className="sv-tabs" role="group" aria-label="Filter orders">
            {FILTERS.map((f) => (
              <button
                key={f.key}
                type="button"
                className={`sv-tab${filter === f.key ? " is-active" : ""}`}
                aria-pressed={filter === f.key}
                onClick={() => setFilter(f.key)}
              >
                {f.label}
                <b>{orders.filter((o) => matches(o, f.key)).length}</b>
              </button>
            ))}
          </div>

          {visible.length === 0 ? (
            <div className="sv-empty">
              <p>No orders here.</p>
            </div>
          ) : (
            <ul className="sv-orders" aria-label="Orders">
              {visible.map((o) => (
                <li key={o.id}>
                  <Link className="sv-order" href={`/orders/${o.orderNumber}`} aria-label={`Order ${o.orderNumber}`}>
                    <span className="sv-order-id">{o.orderNumber}</span>
                    <span className="sv-order-date">Placed {formatOrderDate(o.createdAt)}</span>
                    <StatusBadge status={o.status} />
                    <span className="sv-order-total">{formatMoney(o.total)}</span>
                    <svg className="sv-order-go" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                      <path d="m9 6 6 6-6 6" />
                    </svg>
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </>
      )}

      <p className="sv-help">
        Ordered as a guest? <Link href="/track">Track an order</Link> with its number and email.
      </p>
    </div>
  );
}
