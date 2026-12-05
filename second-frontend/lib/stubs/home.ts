// The home page's marquee: the creed and the welcome coupon in turn, said a few times over so one set is wider
// than a wide screen. The code must exist as a coupon in the console for checkout to take it. Products and categories never live here: they come from
// the catalog (lib/server/catalog.ts).

const CREED = "Every piece has a story. Go write yours.";

export type MarqueeItem = string | { code: string; offer: string };

const DEAL = { code: "AD15", offer: "15% off" };

export const perks: MarqueeItem[] = [CREED, DEAL, CREED, DEAL];
