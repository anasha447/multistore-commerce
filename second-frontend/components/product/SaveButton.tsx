"use client";

// Save to wishlist. A wishlist belongs to an account, so a guest is taken to sign in and brought back here.
import Link from "next/link";
import { useState } from "react";
import { api, ApiError } from "@/lib/api";
import { HeartIcon } from "@/components/ui/icons";

type State = "idle" | "saving" | "saved" | "error";

export function SaveButton({ variantId, authed, returnTo }: { variantId: number | null; authed: boolean; returnTo: string }) {
  const [state, setState] = useState<State>("idle");

  if (!authed) {
    return (
      <Link className="save-btn" href={`/login?next=${encodeURIComponent(returnTo)}`} aria-label="Sign in to save to your wishlist">
        <HeartIcon size={20} />
      </Link>
    );
  }

  const save = async () => {
    if (variantId == null || state === "saving" || state === "saved") return;
    setState("saving");
    try {
      await api.wishlist.addItem({ productVariantId: variantId });
      setState("saved");
    } catch (error) {
      // already on the wishlist counts as saved
      setState(error instanceof ApiError && error.status === 409 ? "saved" : "error");
    }
  };

  return (
    <button
      className={`save-btn${state === "saved" ? " is-saved" : ""}`}
      type="button"
      onClick={save}
      disabled={variantId == null || state === "saving"}
      aria-pressed={state === "saved"}
      aria-label={state === "saved" ? "Saved to your wishlist" : state === "error" ? "Could not save, try again" : "Save to wishlist"}
    >
      <HeartIcon size={20} />
    </button>
  );
}
