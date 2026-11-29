// The cart, the guest basket, the coupon preview and the admin coupon and discount screens, through the running
// storefront and app. Needs the admin's current password in backend/.env (sign-in.mjs keeps it there).
// Prints statuses only, never secrets. Leaves its test data deactivated or removed.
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
  return async (method, path, body) => {
    const headers = { "sec-fetch-site": "same-origin", cookie: Object.entries(jar).map(([k, v]) => `${k}=${v}`).join("; ") };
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
const now = Date.now();
const day = 86_400_000;

// admin: catalog, a discount and a coupon, as the admin screens send them
const admin = browser();
let r = await admin("POST", "/api/session/login", { email: env.ADMIN_EMAIL, password: env.ADMIN_PASSWORD });
check("admin signs in", r.status === 200 && r.json.roles.includes("ADMIN") && !r.json.mustChangePassword, r.status);
r = await admin("POST", "/api/bff/api/categories", { name: `Cart ${tag}`, slug: `cart-${tag}`, displayOrder: 0 });
const category = r.json?.id;
r = await admin("POST", "/api/bff/api/products", { categoryId: category, name: `Ginger Mate ${tag}`, slug: `ginger-${tag}`, basePrice: 400, stockQuantity: 9 });
check("product created", r.status === 201, r.status);
const product = r.json?.id;
r = await admin("GET", `/api/bff/api/products/${product}/variants`);
const variant = r.json?.[0]?.id;

r = await admin("POST", "/api/bff/api/discounts", { productId: product, type: "PERCENTAGE", value: 15, validFrom: new Date(now - day).toISOString(), validTo: new Date(now + day).toISOString() });
check("admin adds a discount", r.status === 201 && r.json.active && r.json.createdBy, r.status);
const discount = r.json?.id;
r = await admin("GET", `/api/bff/api/products/${product}/discounts`);
check("product lists the discount", r.status === 200 && r.json.length === 1 && r.json[0].id === discount, r.status);
r = await admin("GET", `/api/bff/api/products/${product}/variants`);
check("effective price after the discount", r.status === 200 && r.json[0].effectivePrice === 340 && r.json[0].listPrice === 400, `${r.status} ${r.json?.[0]?.effectivePrice}`);

const code = `SMOKE${tag.toUpperCase()}`;
r = await admin("POST", "/api/bff/api/coupons", { code, discountType: "FIXED_AMOUNT", discountValue: 100, minSpend: 500, maxUses: 5, validFrom: new Date(now - day).toISOString(), validUntil: new Date(now + day).toISOString() });
check("admin adds a coupon", r.status === 201 && r.json.usedCount === 0, r.status);
const coupon = r.json?.id;
r = await admin("GET", "/api/bff/api/coupons?size=1000");
check("admin coupon list", r.status === 200 && r.json.content.some((c) => c.code === code) && r.json.page.totalElements >= 1, r.status);
r = await admin("POST", "/api/bff/api/coupons", { code, discountType: "PERCENTAGE", discountValue: 5, validFrom: new Date(now).toISOString(), validUntil: new Date(now + day).toISOString() });
check("same code refused", r.status === 409, r.status);

// a guest: basket in the browser, priced by the app
const guest = browser();
r = await guest("POST", "/api/bff/api/cart/price", { items: [{ productVariantId: variant, quantity: 1 }, { productVariantId: variant, quantity: 1 }] });
check("guest basket priced, duplicates merged", r.status === 200 && r.json.cartId === null && r.json.items.length === 1 && r.json.items[0].quantity === 2 && r.json.subtotal === 680, `${r.status} ${r.json?.subtotal}`);
r = await guest("POST", "/api/bff/api/coupons/validate", { code, subtotal: 340 });
check("coupon below minimum spend", r.status === 200 && r.json.valid === false && r.json.message === "Subtotal is below the minimum spend of 500.00", r.status);
r = await guest("POST", "/api/bff/api/coupons/validate", { code, subtotal: 680 });
check("coupon preview", r.status === 200 && r.json.valid && r.json.discountAmount === 100, `${r.status} ${r.json?.message}`);

// a customer: server cart
const shopper = browser();
r = await shopper("POST", "/api/session/register", { email: `smoke-${tag}@example.com`, password: `Mt-${randomBytes(12).toString("base64url")}9a`, firstName: "Smoke", lastName: "Test" });
check("customer registers and is signed in", r.status === 200 || r.status === 201, r.status);
r = await shopper("GET", "/api/bff/api/cart");
check("empty cart", r.status === 200 && r.json.cartId && r.json.items.length === 0, r.status);
r = await shopper("POST", "/api/bff/api/cart/items", { productVariantId: variant, quantity: 2 });
check("item added", r.status === 201 && r.json.items[0].unitPrice === 340 && r.json.subtotal === 680 && r.json.items[0].stockQuantity === 9, `${r.status} ${r.json?.subtotal}`);
const item = r.json?.items?.[0]?.id;
r = await shopper("POST", "/api/bff/api/cart/items", { productVariantId: variant, quantity: 20 });
check("never above 20 units", r.status === 201 && r.json.items[0].quantity === 20, `${r.status} ${r.json?.items?.[0]?.quantity}`);
r = await shopper("PUT", `/api/bff/api/cart/items/${item}`, { quantity: 3 });
check("quantity changed", r.status === 200 && r.json.items[0].quantity === 3 && r.json.subtotal === 1020, r.status);
r = await shopper("GET", "/api/bff/api/cart");
check("cart read again shows the change", r.status === 200 && r.json.items[0].quantity === 3, r.status);
r = await shopper("GET", "/cart");
check("cart page renders", r.status === 200, r.status);
r = await guest("PUT", `/api/bff/api/cart/items/${item}`, { quantity: 1 });
check("a guest cannot touch the line", r.status === 401 || r.status === 403, r.status);
r = await shopper("DELETE", `/api/bff/api/cart/items/${item}`);
check("item removed", r.status === 204, r.status);
await shopper("POST", "/api/bff/api/cart/items", { productVariantId: variant, quantity: 1 });
r = await shopper("DELETE", "/api/bff/api/cart");
check("cart cleared", r.status === 204 && (await shopper("GET", "/api/bff/api/cart")).json.items.length === 0, r.status);

// leave nothing active behind
r = await admin("DELETE", `/api/bff/api/coupons/${coupon}`);
check("coupon deactivated", r.status === 204 && (await admin("GET", `/api/bff/api/coupons/${coupon}`)).json.active === false, r.status);
r = await admin("DELETE", `/api/bff/api/discounts/${discount}`);
check("discount removed", r.status === 204, r.status);
await admin("DELETE", `/api/bff/api/products/${product}`);
await admin("DELETE", `/api/bff/api/categories/${category}`);

console.log(failures === 0 ? "ALL OK" : `${failures} FAILED`);
process.exit(failures === 0 ? 0 : 1);
