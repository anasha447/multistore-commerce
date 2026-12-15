// Checkout through the running storefront and app: a guest, a signed-in customer, a double click, a retry after
// success, tracking, cancelling, and the admin order steps. Needs the admin's current password in backend/.env
// (sign-in.mjs keeps it there). Prints statuses only, never secrets.
import { randomBytes, randomUUID } from "node:crypto";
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
const address = { recipientName: "Smoke Test", line1: "12 MG Road", city: "Bengaluru", state: "Karnataka", postalCode: "560001", country: "India", phone: "9876543210" };

// admin: something to sell
const admin = browser();
let r = await admin("POST", "/api/session/login", { email: env.ADMIN_EMAIL, password: env.ADMIN_PASSWORD });
check("admin signs in", r.status === 200 && !r.json.mustChangePassword, r.status);
r = await admin("POST", "/api/bff/api/categories", { name: `Checkout ${tag}`, slug: `checkout-${tag}`, displayOrder: 0 });
const category = r.json?.id;
r = await admin("POST", "/api/bff/api/products", { categoryId: category, name: `Lemon Mate ${tag}`, slug: `lemon-${tag}`, basePrice: 300, stockQuantity: 10 });
const product = r.json?.id;
const variant = (await admin("GET", `/api/bff/api/products/${product}/variants`)).json?.[0]?.id;
check("product with 10 in stock", Boolean(variant), r.status);

// a guest
const guest = browser();
r = await guest("GET", "/api/bff/api/orders/payment-methods");
check("payment methods", r.status === 200 && r.json.methods.includes("COD"), JSON.stringify(r.json));
const email = `guest-${tag}@example.com`;
const guestBody = { guestEmail: email, items: [{ productVariantId: variant, quantity: 2 }], shippingAddress: address, paymentMethod: "COD", shippingMethod: "Standard" };
const guestKey = randomUUID();
r = await guest("POST", "/api/bff/api/orders/guest", guestBody, { "Idempotency-Key": guestKey });
check("guest order placed", r.status === 201 && r.json.status === "PENDING" && r.json.total === 600 && r.json.userId === null, `${r.status} ${r.json?.message ?? ""}`);
const guestOrder = r.json;
r = await guest("POST", "/api/bff/api/orders/guest", guestBody, { "Idempotency-Key": guestKey });
check("guest retry gives the same order", r.status === 201 && r.json.id === guestOrder?.id, r.status);
r = await guest("GET", `/api/bff/api/orders/track?number=${guestOrder?.orderNumber}&email=${encodeURIComponent(email)}`);
check("guest tracks with number and email", r.status === 200 && r.json.id === guestOrder?.id && r.json.shippingAddress === null, r.status);
r = await guest("GET", `/api/bff/api/orders/track?number=${guestOrder?.orderNumber}&email=other@example.com`);
check("wrong email is not found", r.status === 404, r.status);
r = await guest("GET", `/order-confirmed?number=${guestOrder?.orderNumber}`);
check("confirmation page renders", r.status === 200, r.status);

// a customer: double click, retry after success, own orders, cancel
const shopper = browser();
r = await shopper("POST", "/api/session/register", { email: `buyer-${tag}@example.com`, password: `Mt-${randomBytes(12).toString("base64url")}9a`, firstName: "Smoke", lastName: "Buyer" });
check("customer registers", r.status === 200 || r.status === 201, r.status);
await shopper("POST", "/api/bff/api/cart/items", { productVariantId: variant, quantity: 1 });
const body = { shippingAddress: address, paymentMethod: "COD", shippingMethod: "Standard" };
const key = randomUUID();
const [a, b] = await Promise.all([1, 2].map(() => shopper("POST", "/api/bff/api/orders", body, { "Idempotency-Key": key })));
const placed = [a, b].filter((x) => x.status === 201);
const busy = [a, b].filter((x) => x.status === 409 && x.json?.code === "REQUEST_IN_PROGRESS");
check("double click gives one order", placed.length >= 1 && placed.length + busy.length === 2 && new Set(placed.map((x) => x.json.id)).size === 1, `${a.status} ${b.status}`);
const order = placed[0]?.json;
r = await shopper("POST", "/api/bff/api/orders", body, { "Idempotency-Key": key });
check("retry after success with an empty cart", r.status === 201 && r.json.id === order?.id, r.status);
r = await shopper("GET", "/api/bff/api/cart");
check("cart emptied", r.status === 200 && r.json.items.length === 0, r.status);
r = await shopper("GET", "/api/bff/api/orders?size=100");
check("my orders list it", r.status === 200 && r.json.content.some((o) => o.id === order?.id), r.status);
r = await shopper("GET", `/api/bff/api/orders/${guestOrder?.id}`);
check("someone else's order is not found", r.status === 404, r.status);
r = await shopper("GET", "/account");
check("account page renders", r.status === 200 || r.status === 307, r.status);
r = await shopper("POST", `/api/bff/api/orders/${order?.id}/cancel`);
check("customer cancels", r.status === 200 && r.json.status === "CANCELLED", r.status);

// admin order steps on the guest order: dispatch (PENDING to PAID), ship, deliver
r = await admin("GET", "/api/bff/api/orders/admin?size=1000&sort=createdAt,desc");
check("admin order list", r.status === 200 && r.json.content.some((o) => o.id === guestOrder?.id), r.status);
r = await admin("PUT", `/api/bff/api/orders/${guestOrder?.id}/status`, { status: "PAID", note: "Dispatched" });
check("mark dispatched", r.status === 200 && r.json.paymentStatus === "COMPLETED", r.status);
r = await admin("PUT", `/api/bff/api/orders/${guestOrder?.id}/shipping`, { shippingMethod: "Standard", trackingNumber: `TRK${tag}` });
check("tracking number", r.status === 200 && r.json.trackingNumber === `TRK${tag}`, r.status);
r = await admin("PUT", `/api/bff/api/orders/${guestOrder?.id}/status`, { status: "SHIPPED" });
check("shipped", r.status === 200 && r.json.shippingStatus === "SHIPPED", r.status);
r = await admin("PUT", `/api/bff/api/orders/${guestOrder?.id}/status`, { status: "DELIVERED" });
check("delivered", r.status === 200 && r.json.status === "DELIVERED", r.status);
r = await admin("GET", `/api/bff/api/orders/${guestOrder?.id}/history`);
check("history has every step", r.status === 200 && r.json.map((h) => h.toStatus).join() === "PENDING,PAID,SHIPPED,DELIVERED", r.json?.map?.((h) => h.toStatus).join());
r = await admin("GET", `/api/bff/api/variants/${variant}`);
check("stock: 10 - 2 (guest) - 1 + 1 (cancelled)", r.status === 200 && r.json.stockQuantity === 8, r.json?.stockQuantity);

await admin("DELETE", `/api/bff/api/products/${product}`);
await admin("DELETE", `/api/bff/api/categories/${category}`);
console.log(failures === 0 ? "ALL OK" : `${failures} FAILED`);
process.exit(failures === 0 ? 0 : 1);
