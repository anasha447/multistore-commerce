import Link from "next/link";
import { MenuIcon } from "@/components/ui/icons";
import { CartButton } from "@/components/cart/CartButton";

/** Sticky top bar: menu · centered logo · search + cart. `menuOnly` (the home page on a phone, where the hero is the
 *  whole first screen): no bar at all, just the menu button floating at the top left over the hero. */
export function TopBar({ menuOnly = false }: { menuOnly?: boolean }) {
  if (menuOnly) {
    return (
      <header className="topbar-float">
        <button className="topbar-action" type="button" aria-label="Menu">
          <MenuIcon />
        </button>
      </header>
    );
  }
  return (
    <header className="topbar topbar-centered">
      <button className="topbar-action" type="button" aria-label="Menu">
        <MenuIcon />
      </button>
      <Link className="logo-center" href="/" aria-label="Adventure Dose home">
        <span className="logo-mark" role="img" aria-label="Adventure Dose logo" />
      </Link>
      <div className="topbar-right">
        <CartButton />
      </div>
    </header>
  );
}
