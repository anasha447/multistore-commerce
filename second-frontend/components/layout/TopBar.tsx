import Link from "next/link";
import { CartButton } from "@/components/cart/CartButton";
import { MobileMenu } from "./MobileMenu";

/** Sticky top bar: menu · centered logo · cart. `menuOnly` (the home page on a phone, where the hero is the
 *  whole first screen): no bar at all, just the menu button floating at the top left once the hero has finished. */
export function TopBar({ menuOnly = false }: { menuOnly?: boolean }) {
  if (menuOnly) {
    return (
      <header className="topbar-float">
        <MobileMenu />
      </header>
    );
  }
  return (
    <header className="topbar topbar-centered">
      <MobileMenu />
      <Link className="logo-center" href="/" aria-label="Adventure Dose home">
        <span className="logo-mark" role="img" aria-label="Adventure Dose logo" />
      </Link>
      <div className="topbar-right">
        <CartButton />
      </div>
    </header>
  );
}
