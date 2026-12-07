"use client";

// The header's account button. Signed out: the rider icon, to sign in (then back to the home page). Signed in: the
// email's Gravatar photo over its first letter, to the account. Asked once per page from /api/session/me, so pages
// stay static.
import { useEffect, useState } from "react";
import Link from "next/link";
import { UserIcon } from "@/components/ui/icons";

type Me = { signedIn: false } | { signedIn: true; staff: boolean; initial: string; photoUrl: string };

export function AccountButton() {
  const [me, setMe] = useState<Me | null>(null);

  useEffect(() => {
    let live = true;
    fetch("/api/session/me", { cache: "no-store" })
      .then((r) => (r.ok ? (r.json() as Promise<Me>) : null))
      .then((m) => live && setMe(m))
      .catch(() => live && setMe(null));
    return () => {
      live = false;
    };
  }, []);

  if (!me?.signedIn) {
    return (
      <Link className="topbar-action" href={me ? "/login" : "/account"} aria-label={me ? "Sign in" : "Account"}>
        <UserIcon size={22} />
      </Link>
    );
  }
  return (
    <Link className="topbar-action" href={me.staff ? "/admin" : "/account"} aria-label="My account">
      <span className="account-avatar">
        {me.initial}
        {/* Gravatar: a tiny external image; next/image remote config isn't warranted for it */}
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src={me.photoUrl} alt="" width={30} height={30} />
      </span>
    </Link>
  );
}
