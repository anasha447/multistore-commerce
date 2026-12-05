"use client";

// The phone's menu: the ☰ button and the drawer it opens from the left. Phones have no bottom tab bar, so the
// drawer carries everything that bar did (search, wishlist, account) besides the shop's own pages. The drawer is
// rendered into <body> so no sticky or blurred bar around the button can trap its fixed position.
// Closes on a link, the close button, the dimmed page, Escape, or a change of page.
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useEffect, useRef, useState, useSyncExternalStore, type ComponentType } from "react";
import { createPortal } from "react-dom";
import { BagIcon, CloseIcon, HeartIcon, HomeIcon, MenuIcon, SearchIcon, UserIcon } from "@/components/ui/icons";

interface Item {
  label: string;
  href: string;
  Icon?: ComponentType<{ size?: number }>;
}

const SHOP: Item[] = [
  { label: "Home", href: "/", Icon: HomeIcon },
  { label: "Shop", href: "/shop", Icon: BagIcon },
  { label: "Search", href: "/search", Icon: SearchIcon },
  { label: "About", href: "/about" },
  { label: "Contact", href: "/contact" },
];

const YOU: Item[] = [
  { label: "Account", href: "/account", Icon: UserIcon },
  { label: "Wishlist", href: "/wishlist", Icon: HeartIcon },
  { label: "My orders", href: "/orders" },
  { label: "Track an order", href: "/track" },
];

const noop = () => () => {};
const isHere = (path: string, href: string) => (href === "/" ? path === "/" : path === href || path.startsWith(`${href}/`));

export function MobileMenu() {
  const path = usePathname() ?? "/";
  // the menu is open on the page it was opened on: going to another page closes it by itself
  const [openOn, setOpenOn] = useState<string | null>(null);
  const open = openOn === path;
  const setOpen = (v: boolean) => setOpenOn(v ? path : null);
  // <body> exists only in the browser: the drawer is drawn after hydration
  const mounted = useSyncExternalStore(noop, () => true, () => false);
  const closeRef = useRef<HTMLButtonElement>(null);
  const buttonRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpenOn(null);
    const { overflow } = document.body.style;
    document.body.style.overflow = "hidden";
    document.addEventListener("keydown", onKey);
    closeRef.current?.focus();
    const button = buttonRef.current;
    return () => {
      document.body.style.overflow = overflow;
      document.removeEventListener("keydown", onKey);
      button?.focus();
    };
  }, [open]);

  const list = (items: Item[]) =>
    items.map(({ label, href, Icon }) => (
      <Link
        key={href}
        href={href}
        className={isHere(path, href) ? "is-active" : undefined}
        aria-current={isHere(path, href) ? "page" : undefined}
        onClick={() => setOpen(false)}
      >
        {Icon ? <Icon size={22} /> : <span className="drawer-dot" aria-hidden="true" />}
        {label}
      </Link>
    ));

  return (
    <>
      <button
        ref={buttonRef}
        className="topbar-action"
        type="button"
        aria-label="Menu"
        aria-expanded={open}
        aria-controls="site-menu"
        onClick={() => setOpen(true)}
      >
        <MenuIcon />
      </button>
      {mounted &&
        createPortal(
          <>
            <div className={`drawer-scrim site-menu${open ? " is-open" : ""}`} onClick={() => setOpen(false)} aria-hidden="true" />
            <nav
              id="site-menu"
              className={`drawer site-menu${open ? " is-open" : ""}`}
              aria-label="Menu"
              aria-hidden={!open}
              inert={!open}
            >
              <div className="drawer-head">
                <span className="logo-mark" role="img" aria-label="Adventure Dose logo" />
                <div className="who">
                  <div className="name">Adventure Dose</div>
                </div>
                <button ref={closeRef} className="drawer-close" type="button" aria-label="Close menu" onClick={() => setOpen(false)}>
                  <CloseIcon />
                </button>
              </div>
              <div className="drawer-label">The shop</div>
              <div className="drawer-nav">{list(SHOP)}</div>
              <div className="drawer-label">You</div>
              <div className="drawer-nav">{list(YOU)}</div>
              <div className="drawer-foot">
                <Link href="/privacy" onClick={() => setOpen(false)}>
                  Privacy
                </Link>
              </div>
            </nav>
          </>,
          document.body,
        )}
    </>
  );
}
