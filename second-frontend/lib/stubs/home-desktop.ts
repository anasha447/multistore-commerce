// Fixed brand copy and links for the desktop home page, header and footer. Products and categories never live here:
// they come from the catalog (lib/server/catalog.ts).

// No category names here: the categories are the store's own and live in the catalog (the shop's tabs).
export const desktopNav = [
  { label: "Shop", href: "/shop" },
  { label: "About", href: "/about" },
  { label: "Contact", href: "/contact" },
];

export const footerColumns = [
  {
    title: "Company",
    links: [
      { label: "About us", href: "/about" },
      { label: "Contact", href: "/contact" },
      { label: "Shipping & returns", href: "/privacy#shipping" },
      { label: "Privacy", href: "/privacy#privacy" },
    ],
  },
  {
    title: "Your orders",
    links: [
      { label: "My account", href: "/account" },
      { label: "My orders", href: "/orders" },
      { label: "Track an order", href: "/track" },
    ],
  },
];
