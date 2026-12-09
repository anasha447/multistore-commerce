// Fixed brand copy and links for the desktop home page, header and footer. Products and categories never live here:
// they come from the catalog (lib/server/catalog.ts).

export const newsTicker = [
  "New drop — Venom Atlas now shipping",
  "Free shipping over $99",
  "Winged Classic — 1 of 1, back in stock",
  "30-day returns",
  "DOT & ECE certified shells",
  "Every piece has a story",
];

// No category names here: the categories are the store's own and live in the catalog (the shop's tabs).
export const desktopNav = [
  { label: "Shop", href: "/shop" },
  { label: "About", href: "/about" },
  { label: "Contact", href: "/contact" },
];

export const footerColumns = [
  {
    title: "Shop",
    links: [{ label: "All gear", href: "/shop" }],
  },
  {
    title: "Company",
    links: [
      { label: "About us", href: "/about" },
      { label: "Our story", href: "/about" },
      { label: "Contact", href: "/contact" },
    ],
  },
  {
    title: "Account",
    links: [
      { label: "My account", href: "/account" },
      { label: "My orders", href: "/orders" },
      { label: "Wishlist", href: "/wishlist" },
      { label: "Search", href: "/search" },
    ],
  },
];
