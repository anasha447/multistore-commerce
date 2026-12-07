"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { OrderResponse } from "@/lib/api";

/** Which order to cancel: an account's own (by id), or a guest's (the number and the email it was placed with). */
type Target = { orderId: number } | { orderNumber: string; email: string };

/** Cancels a PENDING/PAID order; the backend answers 409 once it has shipped. Without `onCancelled` the page is
 *  reloaded from the server, which then shows the order as cancelled. */
export function CancelOrderButton({ onCancelled, ...target }: Target & { onCancelled?: (order: OrderResponse) => void }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const cancel = async () => {
    if (!window.confirm("Cancel this order? This can't be undone.")) return;
    setBusy(true);
    setError(null);
    try {
      const order =
        "orderId" in target ? await api.orders.cancel(target.orderId) : await api.orders.cancelTracked(target.orderNumber, target.email);
      if (onCancelled) onCancelled(order);
      else router.refresh();
    } catch (e) {
      setError(
        e instanceof ApiError && e.isConflict
          ? "This order can no longer be cancelled (it may have shipped)."
          : "Couldn't cancel the order. Please try again.",
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <button className="btn btn-outline btn-block" type="button" onClick={cancel} disabled={busy}>
        {busy ? "Cancelling…" : "Cancel order"}
      </button>
      {error && (
        <p className="co-error" role="alert">
          {error}
        </p>
      )}
    </>
  );
}
