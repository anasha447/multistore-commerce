// Money is sent as 2-dp JSON numbers (server-side BigDecimal). Per API.md §3 we never
// do money arithmetic on the client — totals always come from the server. This helper
// is display-only.
// Both stores sell in Indian rupees: ₹2,499.00, with Indian digit grouping (₹1,00,000.00).
export function formatMoney(amount: number, currency = 'INR', locale = 'en-IN'): string {
  return new Intl.NumberFormat(locale, {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(amount);
}

/** Compact money for chart axes / tight labels, in Indian units: ₹950, ₹1.2k, ₹3.4L (lakh), ₹1.1Cr (crore). */
export function formatMoneyShort(amount: number): string {
  const abs = Math.abs(amount);
  if (abs >= 10_000_000) return `₹${(amount / 10_000_000).toFixed(1)}Cr`;
  if (abs >= 100_000) return `₹${(amount / 100_000).toFixed(1)}L`;
  if (abs >= 1_000) return `₹${(amount / 1_000).toFixed(1)}k`;
  return `₹${Math.round(amount)}`;
}

/** formatMoney for a value that may be missing: a dash instead. */
export const formatMoneyOrDash = (amount: number | null | undefined): string =>
  typeof amount === 'number' ? formatMoney(amount) : '—';
