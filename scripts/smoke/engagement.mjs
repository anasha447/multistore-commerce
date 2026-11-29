// Engagement and dashboards through the running storefront and app: reviews on a product page, the wishlist,
// the contact form, the newsletter code, and every admin dashboard. Needs the admin's current password in
// backend/.env (sign-in.mjs keeps it there). Prints statuses only, never secrets.
import { randomBytes } from "node:crypto";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const WEB = "http://localhost:3100";
const ENV = fileURLToPath(new URL("../../backend/.env", import.meta.url));
const env = Object.fromEntries(readFileSync(ENV, "utf8").split(/\r?\n/).filter((l) => /^\w+=/.test(l)).map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));
let failures = 0;
const check = (name, ok, detail = "") => { if (!ok) failures++; console.log(`${ok ? "ok  " : "FAIL"} ${name} ${detail}`); };

/** One browser: its own cookies. */
function browser() {
  const jar = {};
  return async (method, path, body, extra = {}) => {
    const headers = { "sec-fetch-site": "same-origin", cookie: Object.entries(jar).map(([k, v]) => `${k}=${v}`).join("; "), ...extra };
    if (body) headers["content-type"] = "application/json";
    const r = await fetch(WEB + path, { method, redirect: "manual", headers, body: body ? JSON.stringify(body) : undefined });
    for (const c of r.headers.getSetCookie()) {
      const [pair] = c.split(";"); const i = pair.indexOf("=");
      jar[pair.slice(0, i)] = pair.slice(i + 1);
    }
    const text = await r.text();
    let json = null; try { json = JSON.parse(text); } catch {}
    return { status: r.status, json, text };
  };
}

const tag = Date.now().toString(36);

// admin: a product to talk about
const admin = browser();
let r = await admin("POST", "/api/session/login", { email: env.ADMIN_EMAIL, password: env.ADMIN_PASSWORD });
check("admin signs in", r.status === 200 && !r.json.mustChangePassword, r.status);
r = await admin("POST", "/api/bff/api/categories", { name: `Reviews ${tag}`, slug: `reviews-${tag}`, displayOrder: 0 });
const category = r.json?.id;
const slug = `raw-${tag}`;
r = await admin("POST", "/api/bff/api/products", { categoryId: category, name: `Raw Mate ${tag}`, slug, basePrice: 399, stockQuantity: 10 });
const product = r.json?.id;
const variant = (await admin("GET", `/api/bff/api/products/${product}/variants`)).json?.[0]?.id;
check("product to review", Boolean(product && variant), r.status);

// a customer reviews it and keeps it for later
const shopper = browser();
r = await shopper("POST", "/api/session/register", { email: `fan-${tag}@example.com`, password: `Mt-${randomBytes(12).toString("base64url")}9a`, firstName: "Smoke", lastName: "Fan" });
check("customer registers", r.status === 200 || r.status === 201, r.status);
r = await shopper("POST", `/api/bff/api/products/${product}/reviews`, { rating: 5, comment: "Grassy and bright." });
check("review posted", r.status === 201 && r.json.rating === 5, r.status);
const review = r.json?.id;
r = await shopper("POST", `/api/bff/api/products/${product}/reviews`, { rating: 4 });
check("a second review by the same account is refused", r.status === 409, r.status);
r = await shopper("PUT", `/api/bff/api/reviews/${review}`, { rating: 4, comment: "Grassy, bright, a little sharp." });
check("review edited", r.status === 200 && r.json.rating === 4, r.status);
const visitor = browser();
r = await visitor("GET", `/api/bff/api/products/${product}/reviews/summary`);
check("summary for a visitor", r.status === 200 && r.json.reviewCount === 1 && r.json.averageRating === 4, JSON.stringify(r.json));
r = await visitor("GET", `/api/bff/api/products/${product}/reviews`);
check("reviews page for a visitor", r.status === 200 && r.json.content.length === 1, r.status);
r = await visitor("GET", `/product/${slug}`);
check("product page renders", r.status === 200 && r.text.includes(`Raw Mate ${tag}`), r.status);

r = await shopper("POST", "/api/bff/api/wishlist/items", { productVariantId: variant });
check("wishlist add", r.status === 201, r.status);
r = await shopper("GET", "/api/bff/api/wishlist");
const item = r.json?.items?.find((i) => i.productVariantId === variant);
check("wishlist lists it", r.status === 200 && Boolean(item), r.status);
r = await shopper("GET", "/wishlist");
check("wishlist page renders", r.status === 200, r.status);
r = await visitor("GET", "/api/bff/api/wishlist");
check("no wishlist without an account", r.status === 401, r.status);

// a visitor writes and signs up
r = await visitor("POST", "/api/bff/api/contact", { email: `ask-${tag}@example.com`, queryType: "Product", message: "Is Raw Mate smoked?" });
check("contact form", r.status === 201 && r.json.status === "OPEN", r.status);
const query = r.json?.id;
r = await visitor("GET", "/contact");
check("contact page renders", r.status === 200, r.status);
r = await visitor("POST", "/api/bff/api/subscribers", { email: `news-${tag}@example.com` });
check("newsletter gives a welcome code", r.status === 201 && /^WELCOME15-[A-Z2-9]{6}$/.test(r.json.couponCode ?? ""), r.status);
r = await visitor("POST", "/api/bff/api/subscribers", { email: `news-${tag}@example.com` });
check("a repeat gets no second code", r.status === 201 && r.json.couponCode === null, r.status);

// staff: the inbox, the list, and every dashboard
r = await admin("GET", "/api/bff/api/contact?size=1000");
check("staff see the query", r.status === 200 && r.json.content.some((q) => q.id === query), r.status);
r = await admin("PATCH", `/api/bff/api/contact/${query}/status`, { status: "RESOLVED" });
check("query resolved", r.status === 200 && r.json.status === "RESOLVED", r.status);
r = await admin("GET", "/api/bff/api/subscribers?size=1000");
check("subscriber listed", r.status === 200 && r.json.content.some((s) => s.email === `news-${tag}@example.com`), r.status);
for (const path of ["/sales", "/sales/revenue-trend", "/sales/top-products", "/sales/top-customers", "/sales/orders-by-state",
  "/catalog", "/catalog/low-stock", "/catalog/top-rated", "/catalog/most-wishlisted", "/customers"]) {
  r = await admin("GET", `/api/bff/api/analytics${path}`);
  check(`dashboard ${path}`, r.status === 200 && r.json !== null, r.status);
}
r = await shopper("GET", "/api/bff/api/analytics/sales");
check("a customer sees no dashboard", r.status === 403, r.status);
for (const page of ["/admin", "/admin/customers", "/admin/contacts", "/admin/catalog"]) {
  r = await admin("GET", page);
  check(`admin page ${page}`, r.status === 200, r.status);
}

// tidy up
r = await shopper("DELETE", `/api/bff/api/wishlist/items/${item?.id}`);
check("wishlist remove", r.status === 204, r.status);
r = await shopper("DELETE", `/api/bff/api/reviews/${review}`);
check("review removed by its writer", r.status === 204, r.status);
await admin("DELETE", `/api/bff/api/products/${product}`);
await admin("DELETE", `/api/bff/api/categories/${category}`);
console.log(failures === 0 ? "ALL OK" : `${failures} FAILED`);
process.exit(failures === 0 ? 0 : 1);
