import { createHash } from "node:crypto";
import { NextResponse } from "next/server";
import { getCurrentUser } from "@/lib/server/session";

export const dynamic = "force-dynamic";

/** Who is signed in, as the header's account button shows it: the email's first letter and its Gravatar photo
 *  (d=blank: a transparent image when there is none, so the letter shows through). Nothing else leaves the server. */
export async function GET() {
  const me = await getCurrentUser();
  if (!me) return NextResponse.json({ signedIn: false }, { headers: { "Cache-Control": "no-store" } });
  const hash = createHash("sha256").update(me.email.trim().toLowerCase()).digest("hex");
  return NextResponse.json(
    {
      signedIn: true,
      staff: me.roles.includes("ADMIN") || me.roles.includes("MANAGER"),
      initial: me.email.trim().charAt(0).toUpperCase(),
      photoUrl: `https://gravatar.com/avatar/${hash}?d=blank&s=80`,
    },
    { headers: { "Cache-Control": "no-store" } },
  );
}
