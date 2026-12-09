"use client";

// Cancels a signed-in shopper's own order until it ships; the backend answers 409 after that. The page is then read
// again from the server, which shows the order cancelled and what happens to the money.
import { useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";

export function CancelOrderButton({ orderId }: { orderId: number }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const cancel = async () => {
    if (!window.confirm("Cancel this order? This can't be undone.")) return;
    setBusy(true);
    setError(null);
    try {
      await api.orders.cancel(orderId);
      router.refresh();
    } catch (e) {
      setError(
        e instanceof ApiError && e.isConflict ? "This order can no longer be cancelled; it may have shipped." : "Couldn't cancel the order. Please try again.",
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <button
        type="button"
        disabled={busy}
        onClick={cancel}
        className="w-full rounded-full border border-green py-3 font-body font-bold text-green transition-colors duration-300 hover:border-orange hover:text-orange disabled:opacity-40"
      >
        {busy ? "Cancelling…" : "Cancel order"}
      </button>
      {error && (
        <p role="alert" className="mt-2 font-body text-sm text-orange">
          {error}
        </p>
      )}
    </div>
  );
}
