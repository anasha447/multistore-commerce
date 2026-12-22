// The Adventure storefront end to end on the local stack (node scripts/local/stack.mjs up), and proof that nothing of it
// reaches Matessa: node scripts/smoke/adventure.mjs. Adventure on 127.0.0.1:3000, Matessa on 127.0.0.1:3100.
// Credentials are read from deploy/local and never printed; the first run changes the seeded admin password there.
import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
const root = fileURLToPath(new URL("../../deploy/local/", import.meta.url));
const env = (f) => Object.fromEntries(readFileSync(root + f, "utf8").split(/\r?\n/).filter((l) => /^\w+=/.test(l))
  .map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));
const A = "http://127.0.0.1:3000", M = "http://127.0.0.1:3100";
let failures = 0;
const check = (name, ok, detail = "") => { console.log(`${ok ? "ok  " : "FAIL"} ${name} ${ok ? "" : detail}`); if (!ok) failures++; };

function client(base) {
  const jar = {};
  return async (method, path, body, headers = {}) => {
    const r = await fetch(base + path, {
      method, redirect: "manual",
      headers: { "sec-fetch-site": "same-origin", origin: base, cookie: Object.entries(jar).map(([k, v]) => `${k}=${v}`).join("; "),
        ...(body ? { "content-type": "application/json" } : {}), ...headers },
      body: body ? JSON.stringify(body) : undefined,
    });
    for (const c of r.headers.getSetCookie()) { const [kv] = c.split(";"); const i = kv.indexOf("="); jar[kv.slice(0, i)] = kv.slice(i + 1); }
    const text = await r.text(); let json = null; try { json = JSON.parse(text); } catch {}
    return { status: r.status, json, jar };
  };
}

const tag = Date.now().toString(36);
const admin = client(A);
const a = env("adventure.env");
let r = await admin("POST", "/api/session/login", { email: a.ADMIN_EMAIL, password: a.ADMIN_PASSWORD });
check("Adventure admin signs in on the Adventure storefront", r.status === 200, r.status);
check("its cookies are Adventure's (ad_*), not Matessa's", "ad_access" in r.jar && !("mt_access" in r.jar), Object.keys(r.jar).join());
if (r.json?.mustChangePassword) {
  const next = crypto.randomUUID() + "Aa1!";
  const c = await admin("PUT", "/api/bff/api/users/me/password", { currentPassword: a.ADMIN_PASSWORD, newPassword: next });
  check("first sign-in: the seeded admin password is changed", c.status === 204, c.status);
  writeFileSync(root + "adventure.env", readFileSync(root + "adventure.env", "utf8").replace(/^ADMIN_PASSWORD=.*$/m, `ADMIN_PASSWORD=${next}`), { mode: 0o600 });
  r = await admin("POST", "/api/session/login", { email: a.ADMIN_EMAIL, password: next });
  check("signs in again with the new password", r.status === 200 && !r.json.mustChangePassword, r.status);
}

r = await admin("POST", "/api/bff/api/categories", { name: `Helmets ${tag}`, slug: `helmets-${tag}`, displayOrder: 1 });
check("creates a category", r.status === 201, r.status + JSON.stringify(r.json));
const categoryId = r.json?.id;
r = await admin("POST", "/api/bff/api/products", { categoryId, name: `Test Helmet ${tag}`, slug: `test-helmet-${tag}`, basePrice: 2499, brand: "Adventure Dose" });
check("creates a product", r.status === 201, r.status + JSON.stringify(r.json));
const product = r.json;
r = await admin("POST", `/api/bff/api/products/${product?.id}/variants`, { sku: `AD-${tag}`, size: "M", color: "Black", stockQuantity: 5 });
check("creates a variant with stock 5", r.status === 201, r.status + JSON.stringify(r.json));
const variantId = r.json?.id;

const shopper = client(A);
r = await shopper("GET", `/product/${product?.slug}`);
check("product page renders on Adventure", r.status === 200, r.status);
r = await shopper("POST", "/api/bff/api/cart/price", { items: [{ productVariantId: variantId, quantity: 2 }] });
check("guest cart is priced by Adventure's app", r.status === 200 && Number(r.json?.subtotal) === 4998, r.status + JSON.stringify(r.json));
const address = { recipientName: "Ravi Kumar", line1: "12 Hill Road", city: "Pune", state: "Maharashtra", postalCode: "411001", country: "India", phone: "9000000000" };
r = await shopper("POST", "/api/bff/api/orders/guest",
  { guestEmail: `rider-${tag}@example.com`, items: [{ productVariantId: variantId, quantity: 2 }], shippingAddress: address, paymentMethod: "COD", shippingMethod: "standard" },
  { "idempotency-key": crypto.randomUUID() });
check("guest order is placed", r.status === 201 || r.status === 200, r.status + JSON.stringify(r.json));
const order = r.json;
r = await admin("GET", `/api/bff/api/orders/by-number/${order?.orderNumber}`);
check("Adventure admin sees the order with the customer", r.status === 200 && r.json?.customerName === "Ravi Kumar", r.status + JSON.stringify(r.json?.customerName));
r = await admin("GET", `/api/bff/api/variants/${variantId}`);
check("stock went down to 3", r.json?.stockQuantity === 3 || r.json?.stock === 3, JSON.stringify(r.json));

// ---------- isolation
const m = client(M);
r = await m("GET", `/api/bff/api/products/slug/${product?.slug}`);
check("Matessa does not know Adventure's product", r.status === 404, r.status);
r = await m("GET", `/api/bff/api/variants/${variantId}`);
check("Matessa does not know Adventure's variant", r.status === 404, r.status);
r = await m("POST", "/api/session/login", { email: a.ADMIN_EMAIL, password: a.ADMIN_PASSWORD });
check("Adventure's admin cannot sign in at Matessa", r.status === 401, r.status);
const mAdmin = client(M); const me = env("matessa.env");
const matessaLogin = await mAdmin("POST", "/api/session/login", { email: me.ADMIN_EMAIL, password: me.ADMIN_PASSWORD });
r = await mAdmin("GET", `/api/bff/api/orders/by-number/${order?.orderNumber}`);
check("Matessa's admin cannot see Adventure's order", r.status === 404, r.status);
// a Matessa token carried to Adventure
r = await fetch(A + "/api/bff/api/users/me", { headers: { cookie: `ad_access=${matessaLogin.jar.mt_access}` } });
check("a Matessa token is refused at Adventure", r.status === 401 || r.status === 403, r.status);
console.log(failures === 0 ? "ALL OK" : `${failures} failed`);
process.exit(failures === 0 ? 0 : 1);
