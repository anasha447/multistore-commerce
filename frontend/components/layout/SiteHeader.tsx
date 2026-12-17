import Link from "next/link";
import Image from "next/image";
import { createHash } from "node:crypto";
import { getCurrentUser } from "@/lib/server/session";
import { AccountIcon } from "@/components/ui/icons";
import { CartButton } from "@/components/cart/CartButton";
import { NavLinks } from "./NavLinks";
import { MobileDrawer, type DrawerUser } from "./MobileDrawer";
import { HeaderAfterHero } from "./HeaderAfterHero";


/** Gravatar avatar for the drawer auth block: SHA-256 of the normalized email,
 *  identicon fallback for accounts without a Gravatar. */
function gravatarUrl(email: string, fallback: "identicon" | "blank" = "identicon"): string {
  const hash = createHash("sha256").update(email.trim().toLowerCase()).digest("hex");
  return `https://gravatar.com/avatar/${hash}?d=${fallback}&s=80`;
}

/** The signed-in shopper on the header's account button: the email's Gravatar photo over the email's first letter.
 *  Without a photo, Gravatar answers a transparent image (d=blank), so the letter shows; no script needed. */
type HeaderUser = DrawerUser & { photoUrl: string; initial: string };

/** The v4 header: 3-column grid (nav · centered logo · account/cart), max-w 1360px.
 *  `overlay` floats transparent over a hero (home + Our Story); `solid` sits in flow on
 *  every other page as a dark-green band with cream nav + the cream logo. With `afterHero`
 *  (home), the solid band also slides in at the top once the hero has scrolled away, and out
 *  again when it comes back. Server component — resolves the session itself so the drawer
 *  auth block is correct. */
export async function SiteHeader({
  variant = "solid",
  afterHero = false,
}: {
  variant?: "overlay" | "solid";
  afterHero?: boolean;
}) {
  const me = await getCurrentUser();
  const user: HeaderUser | null = me
    ? {
        name: `${me.firstName ?? ""} ${me.lastName ?? ""}`.trim() || me.email,
        avatarUrl: gravatarUrl(me.email),
        photoUrl: gravatarUrl(me.email, "blank"),
        initial: me.email.trim().charAt(0).toUpperCase(),
        staff: me.roles.includes("ADMIN") || me.roles.includes("MANAGER"),
      }
    : null;

  const header = (kind: "overlay" | "solid") => (
    <header
      className={
        kind === "overlay"
          ? "absolute inset-x-0 top-0 z-40 bg-transparent"
          : "relative z-40 bg-darkgreen shadow-[0_1px_0_rgba(234,219,162,0.12)]"
      }
    >
      <HeaderBar user={user} dark={kind === "solid"} />
    </header>
  );

  return (
    <>
      {header(variant)}
      {afterHero && <HeaderAfterHero>{header("solid")}</HeaderAfterHero>}
    </>
  );
}

/** Off-home pages get the dark-green bar; overlay pages (home, Our Story) keep the
 *  transparent bar floating over their hero. */
function HeaderBar({ user, dark }: { user: HeaderUser | null; dark: boolean }) {
  return (
    <div className="mx-auto grid h-14 nav:h-20 max-w-[1360px] grid-cols-[1fr_auto_1fr] items-center px-4 nav:px-6">
      {/* Left: desktop links / mobile hamburger */}
      <div className="flex items-center">
        <NavLinks dark={dark} />
        <MobileDrawer user={user} dark={dark} />
      </div>

      {/* Center: logo — cream mark on the dark header, gold-tinted-green on overlay. The cream file's drawing sits 3%
          right of its middle, so it is moved back by that. */}
      <Link href="/" aria-label="Matessa home" className="justify-self-center">
        <Image
          src={dark ? "/brand/logo-cream.webp" : "/brand/logo.webp"}
          alt="Matessa"
          width={160}
          height={56}
          priority
          className={`h-[39px] nav:h-[48px] w-auto transition-transform duration-500 hover:scale-105 ${
            dark ? "-translate-x-[3%]" : "[filter:brightness(0.62)_sepia(0.35)]"
          }`}
        />
      </Link>

      {/* Right: account + cart */}
      <div className="flex items-center justify-end gap-1 nav:gap-2">
        <Link
          href={user ? (user.staff ? "/admin" : "/account") : "/login"}
          aria-label={user ? "My account" : "Sign in"}
          className={`hidden nav:grid h-10 w-10 place-items-center rounded-full transition-colors duration-300 hover:text-orange ${
            dark ? "text-craemy" : "text-darkgreen"
          }`}
        >
          {user ? (
            <span
              className={`relative grid h-8 w-8 place-items-center overflow-hidden rounded-full font-body text-sm font-bold ${
                dark ? "bg-craemy text-darkgreen" : "bg-darkgreen text-craemy"
              }`}
            >
              {user.initial}
              {/* Gravatar: plain <img> — external host, tiny, and next/image remote config isn't warranted for this */}
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img src={user.photoUrl} alt="" width={32} height={32} className="absolute inset-0 h-full w-full object-cover" />
            </span>
          ) : (
            <AccountIcon size={22} />
          )}
        </Link>
        <CartButton dark={dark} />
      </div>
    </div>
  );
}
