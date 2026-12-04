"use client";

// The dashboard's first screen: this month's money and the one thing that needs doing, beside India in
// 3D where each state rises by its orders. Devices without WebGL, or asking for less motion, get the
// same figures with a plain ranking of states instead (ADR-0016, eighth amendment).

import dynamic from "next/dynamic";
import Link from "next/link";
import { useEffect, useState } from "react";
import type { StateOrderCount } from "@/lib/api";
import { formatMoney } from "@/lib/utils/money";
import { CountUp } from "./CountUp";

const IndiaTerrain = dynamic(() => import("./three/IndiaTerrain"), { ssr: false });

function canRun3D() {
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return false;
  try {
    return Boolean(document.createElement("canvas").getContext("webgl2"));
  } catch {
    return false;
  }
}

export function DashboardHero({
  revenueMonth,
  monthChange,
  revenueToday,
  revenueYear,
  orders,
  averageOrder,
  newOrders,
  byState,
}: {
  revenueMonth: number;
  monthChange: number | null;
  revenueToday: number;
  revenueYear: number;
  orders: number;
  averageOrder: number;
  newOrders: number;
  byState: StateOrderCount[];
}) {
  const [mode, setMode] = useState<"pending" | "3d" | "flat">("pending");
  useEffect(() => {
    const raf = requestAnimationFrame(() => setMode(canRun3D() ? "3d" : "flat"));
    return () => cancelAnimationFrame(raf);
  }, []);

  const placed = byState.filter((s) => s.orderCount > 0);
  const top = [...placed].sort((a, b) => b.orderCount - a.orderCount).slice(0, 6);
  const topMax = top[0]?.orderCount ?? 1;

  return (
    <section className="dash-hero" aria-label="This month">
      <div className="dash-hero-figures">
        <p className="dh-kicker">Revenue this month</p>
        <p className="dh-money">
          <CountUp value={revenueMonth} money duration={1400} />
        </p>
        <p className="dh-change">
          {monthChange == null
            ? "First month with sales"
            : `${monthChange >= 0 ? "Up" : "Down"} ${Math.abs(monthChange).toFixed(1)}% on last month`}
        </p>
        <dl className="dh-facts">
          <div>
            <dt>Today</dt>
            <dd>{formatMoney(revenueToday)}</dd>
          </div>
          <div>
            <dt>This year</dt>
            <dd>{formatMoney(revenueYear)}</dd>
          </div>
          <div>
            <dt>Orders</dt>
            <dd>
              <CountUp value={orders} />
            </dd>
          </div>
          <div>
            <dt>Average order</dt>
            <dd>{formatMoney(averageOrder)}</dd>
          </div>
        </dl>
        {newOrders > 0 ? (
          <Link className="dh-action" href="/admin/orders?status=PENDING">
            {newOrders === 1 ? "1 new order to dispatch" : `${newOrders} new orders to dispatch`}
          </Link>
        ) : (
          <p className="dh-calm">No orders waiting to be dispatched.</p>
        )}
      </div>

      <div className="dash-hero-map">
        {/* the map's space is kept while it loads, so nothing below it jumps */}
        {mode === "pending" && <div className="terrain" aria-hidden="true" />}
        {mode === "3d" && <IndiaTerrain data={byState} />}
        {mode === "flat" && (
          <ol className="dh-states" aria-label="Orders by state">
            {top.map((s) => (
              <li key={s.state}>
                <span>{s.state}</span>
                <span className="dh-bar" style={{ width: `${(s.orderCount / topMax) * 100}%` }} />
                <b>{s.orderCount}</b>
              </li>
            ))}
            {top.length === 0 && <li className="dh-empty">Orders will show here by state.</li>}
          </ol>
        )}
        <p className="dh-legend">
          {placed.length === 0
            ? "No orders with a state yet."
            : `Orders from ${placed.length} state${placed.length === 1 ? "" : "s"}. The higher a state, the more it ordered.${mode === "3d" ? " Drag to turn it, tap a state for its count." : ""}`}
        </p>
      </div>
    </section>
  );
}
