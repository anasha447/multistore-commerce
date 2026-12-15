/**
 * Ends the session, and forgets what the checkout keeps in this tab: name, phone, address and the last order.
 * False when the session may still be open; the page must say so instead of moving on.
 */
export async function signOut(): Promise<boolean> {
  try {
    const res = await fetch("/api/session/logout", { method: "POST" });
    if (!res.ok) return false;
  } catch {
    return false;
  }
  try {
    const keys = Array.from({ length: sessionStorage.length }, (_, i) => sessionStorage.key(i));
    for (const key of keys) if (key?.startsWith("checkout:")) sessionStorage.removeItem(key);
  } catch {
    /* storage unavailable: nothing was kept */
  }
  return true;
}

/** A saved checkout form carries the email of the account that typed it. A guest's has none, and stays when they sign in. */
export function isOwnForm(saved: { email?: string }, email: string | null): boolean {
  return !saved.email || saved.email === email;
}
