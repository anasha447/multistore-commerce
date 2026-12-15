// BFF proxy for client-side API calls. The browser calls /api/bff/<gateway-path>;
// this handler reads the httpOnly access cookie, forwards to the gateway with a Bearer
// header, and on 401 refreshes (setting new cookies) and retries once. Keeps tokens
// server-only and same-origin (no CORS/cookie-port issues).
import { cookies } from "next/headers";
import { NextResponse, type NextRequest } from "next/server";
import {
  ACCESS_COOKIE,
  REFRESH_COOKIE,
  GATEWAY,
  STORE_HEADERS,
  refreshTokens,
  setAuthCookies,
} from "@/lib/session/cookies";
import { allowedGatewayPath, clientIp, rejectCrossSite } from "@/lib/server/guard";
import { bodyLimit, MAX_BODY, readBody, startUpload } from "@/lib/server/limits";
import { revalidateTag } from "next/cache";
import { CATALOG_TAG } from "@/lib/api/http";

/** Writes that change what the shared catalog reads return: products, variants, images, categories, discounts. */
const CATALOG_WRITE = /^\/api\/(products|variants|images|categories|discounts)(\/|$)/;

async function handle(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const { path } = await ctx.params;
  // Only the gateway areas the storefront uses; never /api/auth (raw tokens), /actuator,
  // /internal, or a path smuggled in with ".." / encoded slashes.
  const gatewayPath = allowedGatewayPath(path);
  if (!gatewayPath) {
    return NextResponse.json({ status: 404, error: "Not Found", message: "No such endpoint." }, { status: 404 });
  }
  const blocked = rejectCrossSite(req);
  if (blocked) return blocked;

  const refresh = (await cookies()).get(REFRESH_COOKIE)?.value;
  const limit = bodyLimit(req.method, gatewayPath, refresh);
  if (limit === MAX_BODY) return forward(req, gatewayPath, limit);
  const endUpload = startUpload();
  if (!endUpload) {
    return NextResponse.json(
      { status: 503, error: "Service Unavailable", message: "Too many uploads at the same time. Please try again in a moment." },
      { status: 503 },
    );
  }
  try {
    return await forward(req, gatewayPath, limit);
  } finally {
    endUpload();
  }
}

async function forward(req: NextRequest, gatewayPath: string, limit: number) {
  const target = `${GATEWAY}${gatewayPath}${req.nextUrl.search}`;

  const jar = await cookies();
  const access = jar.get(ACCESS_COOKIE)?.value;
  const refresh = jar.get(REFRESH_COOKIE)?.value;

  // Forward the body as raw bytes so binary payloads (multipart image uploads) pass
  // through intact, and preserve the Content-Type (incl. the multipart boundary).
  const hasBody = req.method !== "GET" && req.method !== "HEAD";
  const rawBody = hasBody ? await readBody(req, limit) : undefined;
  if (rawBody === null) {
    return NextResponse.json({ status: 413, error: "Payload Too Large", message: "That is too large to send." }, { status: 413 });
  }
  const contentType = req.headers.get("content-type");
  // Forward the client's idempotency key so a retried checkout dedupes at order-service.
  const idempotencyKey = req.headers.get("idempotency-key");
  // The real client address for per-client rate limiting at the gateway. Only the value
  // Caddy wrote is used (lib/server/guard.ts); a browser-supplied X-Forwarded-For is never
  // passed on, or every request could claim a fresh address and a fresh rate-limit bucket.
  const forwardedFor = clientIp(req);

  const send = (token?: string) =>
    fetch(target, {
      method: req.method,
      headers: {
        Accept: "application/json",
        ...STORE_HEADERS, // set server-side: the browser cannot choose another store
        ...(rawBody && rawBody.byteLength > 0 && contentType ? { "Content-Type": contentType } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(idempotencyKey ? { "Idempotency-Key": idempotencyKey } : {}),
        ...(forwardedFor ? { "X-Forwarded-For": forwardedFor } : {}),
      },
      body: rawBody && rawBody.byteLength > 0 ? rawBody : undefined,
      cache: "no-store",
    });

  let upstream: Response;
  let rotated: { accessToken: string; refreshToken: string } | null = null;
  try {
    upstream = await send(access);
    if (upstream.status === 401 && refresh) {
      const tokens = await refreshTokens(refresh, forwardedFor);
      if (typeof tokens === "object") {
        rotated = tokens;
        upstream = await send(tokens.accessToken);
      }
    }
  } catch {
    // The backend could not be reached: answer in the API's own error shape, so the page shows "briefly
    // unavailable" instead of failing on an HTML error page.
    return NextResponse.json(
      { status: 503, error: "Service Unavailable", message: "The store is briefly unavailable. Please try again in a moment." },
      { status: 503 },
    );
  }

  // A catalog write succeeded: drop the shared catalog reads (ADR-0016, third amendment) so the next page shows it.
  if (hasBody && upstream.ok && CATALOG_WRITE.test(gatewayPath)) revalidateTag(CATALOG_TAG, { expire: 0 });

  // Return the upstream bytes verbatim (works for JSON and any binary response).
  const body = await upstream.arrayBuffer();
  const res = new NextResponse(body.byteLength > 0 ? body : null, {
    status: upstream.status,
    headers: { "Content-Type": upstream.headers.get("content-type") ?? "application/json" },
  });
  if (rotated) setAuthCookies(res, rotated.accessToken, rotated.refreshToken);
  return res;
}

export const GET = handle;
export const POST = handle;
export const PUT = handle;
export const PATCH = handle;
export const DELETE = handle;
