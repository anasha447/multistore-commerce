import Link from "next/link";
import { HeartIcon, SearchIcon, UserIcon } from "@/components/ui/icons";
import { CartButton } from "@/components/cart/CartButton";
import { desktopNav } from "@/lib/stubs/home-desktop";

/** Desktop top bar: primary nav (left) · centered logo · actions (right). `afterHero` (the home page): hidden while the
 *  campaign hero plays, it slides in once the hero's scroll has run to the end (HeroExperience sets `ad-hero-done`). */
export function DesktopHeader({ afterHero = false }: { afterHero?: boolean }) {
  return (
    <header className={`dk-topbar${afterHero ? " dk-topbar-after-hero" : ""}`}>
      <nav className="dk-nav" aria-label="Primary">
        {desktopNav.map((item) => (
          <Link key={item.label} href={item.href}>
            {item.label}
          </Link>
        ))}
      </nav>
      <Link className="dk-logo" href="/" aria-label="Adventure Dose home">
        <span className="logo-mark" role="img" aria-label="Adventure Dose logo" />
      </Link>
      <div className="dk-actions">
        <Link className="topbar-action" href="#" aria-label="Search">
          <SearchIcon size={22} />
        </Link>
        <Link className="topbar-action" href="/account" aria-label="Account">
          <UserIcon size={22} />
        </Link>
        <Link className="topbar-action" href="/wishlist" aria-label="Wishlist">
          <HeartIcon size={22} />
        </Link>
        <CartButton />
      </div>
    </header>
  );
}
