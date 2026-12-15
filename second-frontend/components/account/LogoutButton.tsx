"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { useCart } from "@/components/cart/CartContext";
import { signOut } from "@/lib/session/signOut";

/** Clears the session cookie + cart badge, then returns home. Says so when the session could not be ended. */
export function LogoutButton() {
  const router = useRouter();
  const { refresh } = useCart();

  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);

  const logout = async () => {
    setBusy(true);
    setFailed(false);
    const done = await signOut();
    setBusy(false);
    if (!done) return setFailed(true);
    await refresh();
    router.push("/");
    router.refresh();
  };

  return (
    <>
      <button className="btn btn-outline btn-block" type="button" onClick={logout} disabled={busy}>
        {busy ? "Logging out…" : failed ? "Try again" : "Log out"}
      </button>
      {failed && (
        <p className="auth-error" role="alert">
          Couldn&apos;t log you out. You are still signed in.
        </p>
      )}
    </>
  );
}
