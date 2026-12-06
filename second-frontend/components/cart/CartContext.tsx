"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { api } from "@/lib/api";
import type { CartResponse } from "@/lib/api";

export const CART_PLACEHOLDER = "/logo/logo.webp";
const GUEST_KEY = "ad_guest_cart";

/** A guest cart line kept in localStorage. Priced on demand via /api/cart/price so
 *  totals stay server-authoritative (never computed client-side). */
type GuestLine = { productVariantId: number; quantity: number };

/** The guest basket as stored, lines that do not look like lines dropped. */
export function readGuest(): GuestLine[] {
  if (typeof window === "undefined") return [];
  try {
    const raw = JSON.parse(localStorage.getItem(GUEST_KEY) || "[]");
    return Array.isArray(raw)
      ? raw.filter((l) => l && typeof l.productVariantId === "number" && typeof l.quantity === "number")
      : [];
  } catch {
    return [];
  }
}
function writeGuest(lines: GuestLine[]) {
  try {
    localStorage.setItem(GUEST_KEY, JSON.stringify(lines));
  } catch {
    /* storage unavailable — cart is best-effort for guests */
  }
}

/** Empty the guest cart (e.g. after a guest order is placed). Call refresh() after. */
export function clearGuestCart() {
  writeGuest([]);
}
const EMPTY_GUEST_CART: CartResponse = { cartId: null, userId: null, items: [], subtotal: 0 };

interface CartContextValue {
  cart: CartResponse | null;
  images: Record<number, string>;
  count: number;
  subtotal: number;
  isOpen: boolean;
  open: () => void;
  close: () => void;
  refresh: () => Promise<void>;
  /** Adds to the server cart (signed in) or the local guest cart. Does not open the drawer. */
  addItem: (productVariantId: number, quantity?: number) => Promise<void>;
  setQty: (itemId: number, quantity: number) => Promise<void>;
  removeItem: (itemId: number) => Promise<void>;
}

const CartCtx = createContext<CartContextValue | null>(null);

export function useCart(): CartContextValue {
  const ctx = useContext(CartCtx);
  if (!ctx) throw new Error("useCart must be used within <CartProvider>");
  return ctx;
}

/** `authed` is derived server-side from the session cookie (see the root layout). It flips
 *  to true after login via router.refresh(), which triggers the guest→account cart merge. */
export function CartProvider({ children, authed }: { children: ReactNode; authed: boolean }) {
  const [cart, setCart] = useState<CartResponse | null>(null);
  const [images, setImages] = useState<Record<number, string>>({});
  const [isOpen, setIsOpen] = useState(false);
  const imgCache = useRef<Map<number, string>>(new Map());
  // Every change to the cart takes a ticket; an answer is shown only if no newer change started after it, so a slow
  // answer to an old click can never overwrite a newer one.
  const ticket = useRef(0);

  // Resolve a primary image per cart line (backend cart lines carry none). Cached.
  const enrich = useCallback(async (c: CartResponse) => {
    const missing = c.items.filter((i) => !imgCache.current.has(i.productVariantId));
    await Promise.all(
      missing.map(async (i) => {
        try {
          const ps = await api.variants.getPriceStock(i.productVariantId);
          const imgs = await api.images.listForProduct(ps.productId);
          const primary = imgs.find((x) => x.primary) ?? imgs[0];
          imgCache.current.set(i.productVariantId, primary?.url ?? CART_PLACEHOLDER);
        } catch {
          imgCache.current.set(i.productVariantId, CART_PLACEHOLDER);
        }
      }),
    );
    if (missing.length > 0) setImages(Object.fromEntries(imgCache.current));
  }, []);

  const apply = useCallback(
    async (c: CartResponse, mine: number) => {
      if (mine !== ticket.current) return; // a newer change is on its way
      setCart(c);
      await enrich(c);
    },
    [enrich],
  );

  // Guest cart: re-price the local lines (or show empty). A failed pricing keeps what is shown.
  const priceGuest = useCallback(async () => {
    const mine = ++ticket.current;
    const lines = readGuest();
    if (lines.length === 0) {
      setCart(EMPTY_GUEST_CART);
      return;
    }
    try {
      await apply(await api.cart.price(lines), mine);
    } catch {
      /* keep what is shown */
    }
  }, [apply]);

  // A failed refresh keeps the last cart that loaded; null only when none ever did (the checkout then offers to retry).
  const refresh = useCallback(async () => {
    if (authed) {
      const mine = ++ticket.current;
      try {
        await apply(await api.cart.get(), mine);
      } catch {
        /* keep what is shown */
      }
    } else {
      await priceGuest();
    }
  }, [authed, apply, priceGuest]);

  // Mount + auth transitions. On sign-in, merge any guest cart into the server cart first.
  useEffect(() => {
    let cancelled = false;
    (async () => {
      if (authed) {
        const guest = readGuest();
        if (guest.length > 0) {
          for (const l of guest) {
            try {
              await api.cart.addItem({ productVariantId: l.productVariantId, quantity: l.quantity });
            } catch {
              /* skip lines that can't be added (gone/out of stock) */
            }
          }
          writeGuest([]);
        }
        const mine = ++ticket.current;
        try {
          const c = await api.cart.get();
          if (!cancelled) await apply(c, mine);
        } catch {
          /* nothing loaded yet: the cart stays empty until a refresh works */
        }
      } else if (!cancelled) {
        await priceGuest();
      }
    })();
    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [authed]);

  const addItem = useCallback(
    async (productVariantId: number, quantity = 1) => {
      if (authed) {
        const mine = ++ticket.current;
        await apply(await api.cart.addItem({ productVariantId, quantity }), mine);
        return;
      }
      const lines = readGuest();
      const existing = lines.find((l) => l.productVariantId === productVariantId);
      if (existing) existing.quantity += quantity;
      else lines.push({ productVariantId, quantity });
      writeGuest(lines);
      await priceGuest();
    },
    [authed, apply, priceGuest],
  );

  const setQty = useCallback(
    async (itemId: number, quantity: number) => {
      if (authed) {
        if (quantity <= 0) {
          await api.cart.removeItem(itemId);
          await refresh();
        } else {
          const mine = ++ticket.current;
          await apply(await api.cart.updateItem(itemId, { quantity }), mine);
        }
        return;
      }
      // guest lines are keyed by productVariantId (see /api/cart/price)
      let lines = readGuest();
      if (quantity <= 0) lines = lines.filter((l) => l.productVariantId !== itemId);
      else {
        const l = lines.find((x) => x.productVariantId === itemId);
        if (l) l.quantity = quantity;
      }
      writeGuest(lines);
      await priceGuest();
    },
    [authed, apply, refresh, priceGuest],
  );

  const removeItem = useCallback(
    async (itemId: number) => {
      if (authed) {
        await api.cart.removeItem(itemId);
        await refresh();
        return;
      }
      writeGuest(readGuest().filter((l) => l.productVariantId !== itemId));
      await priceGuest();
    },
    [authed, refresh, priceGuest],
  );

  const value = useMemo<CartContextValue>(
    () => ({
      cart,
      images,
      count: cart?.items.reduce((s, i) => s + i.quantity, 0) ?? 0,
      subtotal: cart?.subtotal ?? 0,
      isOpen,
      open: () => setIsOpen(true),
      close: () => setIsOpen(false),
      refresh,
      addItem,
      setQty,
      removeItem,
    }),
    [cart, images, isOpen, refresh, addItem, setQty, removeItem],
  );

  return <CartCtx.Provider value={value}>{children}</CartCtx.Provider>;
}
