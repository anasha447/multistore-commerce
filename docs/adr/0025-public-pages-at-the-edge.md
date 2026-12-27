# ADR-0025: Cloudflare may keep public pages for a minute

Status: accepted, 17 December 2026.

## Context

The storefronts build every page for every visitor and answer `no-store`, so each page view reaches our one server.
Public pages are the same for every visitor without a session: the cart lives in the browser until sign-in. Next.js
cannot set this header itself: it starts sending a page before it knows how the page ends, and Matessa's storefront is
frozen (ADR-0016).

## Decision

1. **Caddy marks the pages.** It adds `Cloudflare-CDN-Cache-Control: public, max-age=60`. Only Cloudflare reads that
   header, and removes it. `Cache-Control` stays `no-store`, so a browser never keeps a page and a visitor who signs in
   does not see the signed-out copy.
2. **A list, not a pattern.** `/`, `/shop`, `/product/*`, `/about`, `/contact`, `/what-is-mate`, `/privacy-policy`,
   `/privacy` and `/shipping-returns`. A new page is not kept until it is added here.
3. **All of these must hold:** `GET`, answer 200, no session cookie of either store.
4. **Menu preloads are kept apart.** Next.js answers the same path with a page or with preload data, depending on the
   `RSC` header, which Cloudflare does not look at. A preload is marked only at an address with `_rsc`, a page only
   without it.
5. **Not while the app is down.** A page built then answers 200 with an empty shop. Before a page that could be marked,
   Caddy asks the app's readiness (the app and its database). Not ready, or no answer within about two seconds: the page is
   served, unmarked.

Nothing is kept until Cloudflare's cache rules are switched on (#280). Those rules must respect this header, never replace it
with a fixed time.

## Consequences

- A price or stock change can take a minute more to show to visitors without a session, on top of the storefront's own minute
  (ADR-0016, third amendment). Checkout reads live values.
- One small readiness call for each public page that reaches the server.
- If the app fails between that call and the page's own reads, an incomplete page can be kept, for a minute at most.
- `scripts/ci/edge-pages.test.mjs` runs the real Caddyfile in CI against stand-in servers and proves points 1 to 5.

## Amendment, 18 December 2026: cleared after a storefront release (#279)

A kept page names the script files of the storefront that built it, and a new storefront no longer has them. After a release
that moves a storefront, the release clears Cloudflare's copies of that store's host (`scripts/ci/purge-edge.mjs`), also when
the release failed later on. The token can only clear the cache. Without a token, or when clearing fails, the release goes
on with a warning, and the copies expire on their own within the minute above.

## Amendment, 27 December 2026: the rules in Cloudflare (#280)

The mark does nothing until Cloudflare may cache pages at all. Each domain gets these cache rules, in this order; when two
rules disagree, the last one that matches wins.

1. **Resized pictures** (since 19 December): path starts with `/_next/image`; eligible; edge time from the header.
2. **Public pages**: eligible for cache; edge time "use cache-control header if present, bypass cache if not"; browser time
   "respect origin". Without the last setting the domain's own browser time (4 hours) could replace `no-store`.
   ```
   (http.request.uri.path in {"/" "/shop" "/about" "/contact" "/what-is-mate" "/privacy-policy" "/privacy" "/shipping-returns"} or starts_with(http.request.uri.path, "/product/")) and not http.cookie contains "_access=" and not http.cookie contains "_refresh="
   ```
   The cookie part matters: Caddy never sees a request that Cloudflare answers from a copy, so without it a signed-in visitor
   would get the copy made for others.
3. **Never private pages**, always last: bypass cache.
   ```
   starts_with(http.request.uri.path, "/api/") or starts_with(http.request.uri.path, "/admin") or starts_with(http.request.uri.path, "/account") or starts_with(http.request.uri.path, "/cart") or starts_with(http.request.uri.path, "/checkout") or starts_with(http.request.uri.path, "/order") or starts_with(http.request.uri.path, "/login")
   ```

The list in rule 2 is the list in decision 2. A new public page is added in both places.

Caddy also keeps both storefronts' own pictures for a day. Until now Adventure's folders were missing from that list, so
Cloudflare asked the server for each of its pictures. A missing picture (404) is never kept.
