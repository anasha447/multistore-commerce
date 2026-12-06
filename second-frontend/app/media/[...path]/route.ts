// Uploaded product images (/media/<store>/<file>.webp) come from the backend. This passes them through with the
// backend's address read when the request arrives: a next.config rewrite is fixed when the image is built, before
// API_GATEWAY_URL is known, so in a container it pointed at localhost and every picture showed only its name.
// On the server Caddy answers /media/* itself and this route is not reached.
import { GATEWAY } from "@/lib/session/cookies";

const FILE = /^[a-z0-9-]+\/[0-9a-f]{32}\.webp$/;

export async function GET(_req: Request, { params }: { params: Promise<{ path: string[] }> }) {
  const path = (await params).path.join("/");
  if (!FILE.test(path)) return new Response(null, { status: 404 });
  const upstream = await fetch(`${GATEWAY}/media/${path}`, { cache: "no-store" }).catch(() => null);
  if (!upstream) return new Response(null, { status: 502 });
  const headers = new Headers();
  for (const name of ["content-type", "content-length", "cache-control", "etag", "last-modified"]) {
    const value = upstream.headers.get(name);
    if (value) headers.set(name, value);
  }
  return new Response(upstream.body, { status: upstream.status, headers });
}
