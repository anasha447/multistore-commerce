/** A new password ends every session, this one too, so the page signs in with it at once. False when that did not work. */
export async function signInAgain(email: string, password: string): Promise<boolean> {
  try {
    const res = await fetch("/api/session/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password }),
    });
    return res.ok;
  } catch {
    return false;
  }
}
