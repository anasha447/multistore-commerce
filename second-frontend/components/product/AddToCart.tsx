"use client";

// Adds the chosen variant to the cart (guests too: their cart lives here and joins the account on sign-in).
// After adding, the button says "Added" with a tick for a moment, then becomes "View cart" (opens the drawer);
// choosing another size turns it back into "Add to cart".
import { useEffect, useState } from "react";
import { useCart } from "@/components/cart/CartContext";

type Status = "idle" | "loading" | "added" | "error";

export function AddToCart({
  variantId,
  disabled,
  soldOut = false,
}: {
  variantId: number | null;
  disabled?: boolean;
  soldOut?: boolean;
}) {
  const [status, setStatus] = useState<Status>("idle");
  const [addedVariant, setAddedVariant] = useState<number | null>(null);
  const { addItem, open } = useCart();

  const inCart = addedVariant !== null && addedVariant === variantId;

  useEffect(() => {
    if (status !== "added") return;
    const t = window.setTimeout(() => setStatus("idle"), 1400);
    return () => window.clearTimeout(t);
  }, [status]);

  const onClick = async () => {
    if (inCart) {
      open();
      return;
    }
    if (variantId == null) return;
    setStatus("loading");
    try {
      await addItem(variantId, 1);
      setAddedVariant(variantId);
      setStatus("added");
    } catch {
      setStatus("error");
    }
  };

  const label = soldOut
    ? "Sold out"
    : status === "added" && inCart
      ? "Added"
      : inCart
        ? "View cart"
        : status === "loading"
          ? "Adding…"
          : status === "error"
            ? "Try again"
            : "Add to cart";

  return (
    <button
      className={`btn ${inCart && status !== "added" ? "btn-incart" : "btn-primary"} btn-block pdp-add${status === "added" ? " is-added" : ""}`}
      type="button"
      onClick={onClick}
      disabled={disabled || status === "loading"}
      aria-live="polite"
    >
      {status === "added" && inCart && (
        <svg className="pdp-tick" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" aria-hidden="true">
          <path d="m5 12.5 4.5 4.5L19 7.5" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      )}
      {label}
    </button>
  );
}
