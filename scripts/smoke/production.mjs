// The 60 storefront checks (TESTING 4) against the production images, through Caddy, for both stores.
// Start the stack first: node scripts/local/stack.mjs up. Every request carries the header Cloudflare's tunnel would add.
// The first run changes each seeded admin password and keeps the new one in deploy/local/<store>.env.
// Prints statuses only, never secrets.
import { randomBytes, randomUUID } from "node:crypto";
import { execFileSync } from "node:child_process";
import { request } from "node:http";
import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const CADDY = { host: "127.0.0.1", port: 8088 };
const MAIL = "http://127.0.0.1:8025";
const local = fileURLToPath(new URL("../../deploy/local/", import.meta.url));
const read = (store) => Object.fromEntries(readFileSync(`${local}${store}.env`, "utf8").split(/\r?\n/)
  .filter((l) => /^\w+=/.test(l)).map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));
const domain = { matessa: "matessa.localhost", adventure: "adventure.localhost" };
const secret = () => `Mt-${randomBytes(12).toString("base64url")}9a`;
const visitor = () => `198.51.${Math.floor(Math.random() * 256)}.${1 + Math.floor(Math.random() * 254)}`;
const tag = Date.now().toString(36);

const EXPECTED = 60; // a check that silently did not run fails the script: change this when adding one
let count = 0, failures = 0;
const check = (name, ok, detail = "") => {
  count++;
  if (!ok) failures++;
  console.log(`${ok ? "ok  " : "FAIL"} ${String(count).padStart(2)} ${name} ${ok ? "" : detail}`);
};

/** A browser on one store: its own cookies and its own visitor address. */
function browser(store, ip = visitor()) {
  const jar = {};
  const call = (method, path, body, extra = {}) => new Promise((resolve, reject) => {
    const raw = Buffer.isBuffer(body);
    const payload = body === undefined ? undefined : raw ? body : Buffer.from(JSON.stringify(body));
    const headers = {
      host: domain[store], "sec-fetch-site": "same-origin", cookie: Object.entries(jar).map(([k, v]) => `${k}=${v}`).join("; "),
      ...(ip ? { "cf-connecting-ip": ip } : {}),
      ...(payload && !raw ? { "content-type": "application/json" } : {}),
      ...(payload ? { "content-length": payload.length } : {}),
      ...extra,
    };
    const req = request({ ...CADDY, method, path, headers }, (res) => {
      const chunks = [];
      res.on("data", (c) => chunks.push(c));
      res.on("end", () => {
        for (const c of [res.headers["set-cookie"] ?? []].flat()) {
          const [pair] = c.split(";"); const i = pair.indexOf("="); const k = pair.slice(0, i), v = pair.slice(i + 1);
          if (v === "" || /max-age=0/i.test(c)) delete jar[k]; else jar[k] = v;
          call.lastCookie = c;
        }
        const bytes = Buffer.concat(chunks); const text = bytes.toString("utf8");
        let json = null; try { json = JSON.parse(text); } catch {}
        resolve({ status: res.statusCode, headers: res.headers, json, text, bytes });
      });
    });
    req.on("error", reject);
    if (payload) req.write(payload);
    req.end();
  });
  call.jar = jar;
  return call;
}

async function mails(to) {
  for (let i = 0; i < 20; i++) {
    const r = await fetch(`${MAIL}/api/v1/search?query=${encodeURIComponent(`to:"${to}"`)}`).then((x) => x.json());
    if (r.messages_count > 0) return r.messages;
    await new Promise((done) => setTimeout(done, 500));
  }
  return [];
}

/** Signs the store's admin in, changing the seeded password on the first run. */
async function admin(store) {
  const settings = read(store);
  const a = browser(store);
  let r = await a("POST", "/api/session/login", { email: settings.ADMIN_EMAIL, password: settings.ADMIN_PASSWORD });
  if (r.json?.mustChangePassword) {
    const next = secret();
    a.forced = (await a("GET", "/api/bff/api/admin/users")).status;
    r = await a("PUT", "/api/bff/api/users/me/password", { currentPassword: settings.ADMIN_PASSWORD, newPassword: next });
    a.changed = r.status;
    if (r.status === 204) {
      const file = `${local}${store}.env`;
      writeFileSync(file, readFileSync(file, "utf8").replace(/^ADMIN_PASSWORD=.*$/m, `ADMIN_PASSWORD=${next}`), { mode: 0o600 });
    }
    r = await a("POST", "/api/session/login", { email: settings.ADMIN_EMAIL, password: next });
  }
  a.signedIn = r.status === 200 && r.json.roles.includes("ADMIN") && !r.json.mustChangePassword;
  return a;
}

// ---------- the edge
const anon = browser("matessa");
let r = await browser("matessa", null)("GET", "/");
check("Caddy refuses a request that did not come through Cloudflare", r.status === 403, r.status);
r = await anon("POST", "/media/matessa/x.webp", Buffer.from("x"), { "content-type": "image/webp" });
check("nothing can be written to /media", r.status === 405, r.status);
r = await anon("GET", "/");
check("Matessa home page", r.status === 200 && /Matessa/i.test(r.text), r.status);
check("security headers on pages", /DENY/.test(r.headers["x-frame-options"]) && r.headers["x-content-type-options"] === "nosniff"
  && Boolean(r.headers["content-security-policy"]) && /max-age=31536000/.test(r.headers["strict-transport-security"] ?? ""), JSON.stringify(r.headers));
check("no server banner", !r.headers.server && !r.headers["x-powered-by"], `${r.headers.server} ${r.headers["x-powered-by"]}`);
r = await browser("adventure")("GET", "/");
check("second store home page", r.status === 200, r.status);
r = await browser("adventure")("GET", "/api/bff/api/products?size=1");
check("second store's storefront reaches its own app", r.status === 200 && Array.isArray(r.json?.content), r.status);

// ---------- a shopper
const shopper = browser("matessa"); const email = `shopper-${tag}@example.com`; const password = secret();
r = await shopper("POST", "/api/session/register", { email, password, firstName: "Asha", lastName: "Rao" });
check("sign-up signs in", r.status === 201 && r.json.autoLogin, r.status);
check("cookies are httpOnly and SameSite", /httponly/i.test(shopper.lastCookie) && /samesite=lax/i.test(shopper.lastCookie), shopper.lastCookie);
check("no token in the answer", !/eyJ/.test(r.text));
r = await shopper("GET", "/api/bff/api/users/me");
check("me", r.status === 200 && r.json.email === email, r.status);
let before = shopper.jar.mt_refresh; shopper.jar.mt_access = shopper.jar.mt_access.slice(0, -6) + "AAAAAA";
r = await shopper("GET", "/api/bff/api/users/me");
check("a bad access token is refreshed by the BFF", r.status === 200 && shopper.jar.mt_refresh !== before, r.status);
before = shopper.jar.mt_refresh; delete shopper.jar.mt_access;
r = await shopper("GET", "/account");
check("a page opened with an expired access cookie stays signed in", r.status === 200 && shopper.jar.mt_refresh !== before, r.status);
r = await shopper("POST", "/api/session/login", { email, password }, { "sec-fetch-site": "cross-site" });
check("cross-site sign-in refused", r.status === 403, r.status);
r = await shopper("GET", "/api/bff/api/admin/users");
check("a shopper is kept out of staff pages", r.status === 403, r.status);
r = await shopper("POST", "/api/bff/api/products", { name: "Nope", slug: `nope-${tag}`, basePrice: 1 });
check("a shopper cannot create a product", r.status === 403, r.status);
r = await anon("GET", "/api/bff/api/orders/admin");
check("a visitor cannot list orders", r.status === 401, r.status);

// ---------- the admin, first sign-in
const boss = await admin("matessa");
check("admin was closed until the password changed", boss.forced === undefined || boss.forced === 403, boss.forced);
check("forced password change", boss.changed === undefined || boss.changed === 204, boss.changed);
check("admin signs in with the new password", boss.signedIn);

// ---------- catalog with an image
r = await boss("POST", "/api/bff/api/categories", { name: `Prod ${tag}`, slug: `prod-${tag}`, displayOrder: 0 });
check("category created", r.status === 201, r.status);
const category = r.json?.id;
r = await boss("POST", "/api/bff/api/products", { categoryId: category, name: `Yerba Prod ${tag}`, slug: `yerba-${tag}`, basePrice: 300, stockQuantity: 5 });
check("product with 5 in stock", r.status === 201, r.status);
const product = r.json?.id;
const variant = (await boss("GET", `/api/bff/api/products/${product}/variants`)).json?.[0]?.id;
const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAQAAAADCAIAAAA7ljmRAAAAEElEQVR4nGOwi9eFIwacHAC5lwl5yLTigAAAAABJRU5ErkJggg==", "base64");
const boundary = `----prod${tag}`;
const form = Buffer.concat([
  Buffer.from(`--${boundary}\r\nContent-Disposition: form-data; name="primary"\r\n\r\ntrue\r\n`),
  Buffer.from(`--${boundary}\r\nContent-Disposition: form-data; name="file"; filename="tin.png"\r\nContent-Type: image/png\r\n\r\n`),
  PNG, Buffer.from(`\r\n--${boundary}--\r\n`),
]);
r = await boss("POST", `/api/bff/api/products/${product}/images/upload`, form, { "content-type": `multipart/form-data; boundary=${boundary}` });
check("image uploaded, stored in the bucket", r.status === 201 && /^\/media\/matessa\/[0-9a-f]{32}\.webp$/.test(r.json?.url), `${r.status} ${r.json?.message ?? ""}`);
const image = r.json?.url;
r = await anon("GET", image ?? "/media/none");
check("image loads through Caddy as WebP", r.status === 200 && r.bytes.subarray(8, 12).toString() === "WEBP", `${r.status} ${r.headers["content-type"]}`);
check("image cached for a year", /max-age=31536000/.test(r.headers["cache-control"] ?? "") && /immutable/.test(r.headers["cache-control"] ?? ""), r.headers["cache-control"]);
r = await anon("GET", `/product/yerba-${tag}`);
check("product page shows it with its image", r.status === 200 && r.text.includes(`Yerba Prod ${tag}`) && r.text.includes(image?.split("/").pop() ?? "?"), r.status);

// ---------- cart and checkout
r = await shopper("POST", "/api/bff/api/cart/items", { productVariantId: variant, quantity: 2 });
check("added to the cart", r.status === 201, r.status);
r = await shopper("GET", "/api/bff/api/cart");
check("cart prices the line", r.status === 200 && r.json.items[0]?.quantity === 2 && r.json.subtotal === 600, `${r.status} ${r.json?.subtotal}`);
const address = { recipientName: "Prod Test", line1: "12 MG Road", city: "Bengaluru", state: "Karnataka", postalCode: "560001", country: "India", phone: "9876543210" };
const order = { shippingAddress: address, paymentMethod: "COD", shippingMethod: "Standard" };
const key = randomUUID();
const [a, b] = await Promise.all([1, 2].map(() => shopper("POST", "/api/bff/api/orders", order, { "Idempotency-Key": key })));
const placed = [a, b].filter((x) => x.status === 201);
check("a double click places one order", placed.length >= 1 && new Set(placed.map((x) => x.json.id)).size === 1
  && [a, b].every((x) => x.status === 201 || x.json?.code === "REQUEST_IN_PROGRESS"), `${a.status} ${b.status}`);
const mine = placed[0]?.json;
r = await shopper("POST", "/api/bff/api/orders", order, { "Idempotency-Key": key });
check("a replay after success gives the same order", r.status === 201 && r.json.id === mine?.id, r.status);
const guest = browser("matessa"); const guestEmail = `guest-${tag}@example.com`;
const guestOrder = { guestEmail, items: [{ productVariantId: variant, quantity: 2 }], shippingAddress: address, paymentMethod: "COD", shippingMethod: "Standard" };
r = await guest("POST", "/api/bff/api/orders/guest", guestOrder, { "Idempotency-Key": randomUUID() });
check("guest checkout", r.status === 201 && r.json.userId === null && r.json.total === 600, `${r.status} ${r.json?.message ?? ""}`);
const theirs = r.json;
r = await guest("POST", "/api/bff/api/orders/guest", { ...guestOrder, items: [{ productVariantId: variant, quantity: 2 }] }, { "Idempotency-Key": randomUUID() });
check("oversell refused: 1 left, 2 asked", r.status === 409, `${r.status} ${r.json?.message ?? ""}`);
r = await guest("GET", `/api/bff/api/orders/track?number=${theirs?.orderNumber}&email=${encodeURIComponent(guestEmail)}`);
check("guest tracks with number and email", r.status === 200 && r.json.id === theirs?.id && r.json.shippingAddress === null, r.status);
r = await guest("GET", `/api/bff/api/orders/track?number=${theirs?.orderNumber}&email=other@example.com`);
check("tracking with another email is not found", r.status === 404, r.status);
r = await shopper("GET", `/api/bff/api/orders/${theirs?.id}`);
check("someone else's order is not found", r.status === 404, r.status);
const confirmation = await mails(guestEmail);
check("confirmation mail went out by SMTP", confirmation.length === 1 && confirmation[0].Subject.includes(theirs?.orderNumber ?? "?"), confirmation.length);
r = await shopper("POST", `/api/bff/api/orders/${mine?.id}/cancel`);
check("the customer cancels", r.status === 200 && r.json.status === "CANCELLED", r.status);
r = await boss("GET", `/api/bff/api/variants/${variant}`);
check("stock: 5 - 2 - 2 + 2 (cancelled)", r.status === 200 && r.json.stockQuantity === 3, r.json?.stockQuantity);
r = await boss("PUT", `/api/bff/api/orders/${theirs?.id}/status`, { status: "PAID", note: "Dispatched" });
check("staff marks the guest order dispatched", r.status === 200 && r.json.paymentStatus === "COMPLETED", r.status);
r = await boss("GET", "/api/bff/api/analytics/sales");
check("sales dashboard", r.status === 200 && typeof r.json.totalOrders === "number", r.status);

// ---------- staff
const manager = { email: `manager-${tag}@example.com`, password: secret(), firstName: "Dev", lastName: "Nair" };
r = await boss("POST", "/api/bff/api/admin/users", manager);
check("manager created, must change the password", r.status === 201 && r.json.mustChangePassword, r.status);
const managerId = r.json?.id;
const staff = browser("matessa");
r = await staff("POST", "/api/session/login", { email: manager.email, password: manager.password });
check("manager signs in and is told to change it", r.status === 200 && r.json.mustChangePassword, r.status);
r = await staff("GET", "/api/bff/api/orders/admin");
check("closed until the manager changes it", r.status === 403, r.status);
const managerPassword = secret();
r = await staff("PUT", "/api/bff/api/users/me/password", { currentPassword: manager.password, newPassword: managerPassword });
check("manager changes the password", r.status === 204, r.status);
await staff("POST", "/api/session/login", { email: manager.email, password: managerPassword });
r = await staff("GET", "/api/bff/api/orders/admin");
check("manager sees orders", r.status === 200, r.status);
r = await staff("POST", "/api/bff/api/admin/users", { ...manager, email: `other-${tag}@example.com` });
check("a manager cannot create staff", r.status === 403, r.status);
const notice = await mails(manager.email);
const body = notice[0] ? await fetch(`${MAIL}/api/v1/message/${notice[0].ID}`).then((x) => x.json()) : {};
check("new-manager mail, without the password", notice.length === 1 && Boolean(body.Text) && !`${body.Text}${body.HTML}`.includes(manager.password), notice.length);
r = await boss("PUT", `/api/bff/api/admin/users/${managerId}/status`, { enabled: false });
check("manager disabled", r.status === 200, r.status);
r = await staff("GET", "/api/bff/api/users/me");
check("a disabled manager is out at once", r.status === 401, r.status);

// ---------- two stores
// Each storefront is fixed to its store in code; so to send the second store's app a call made for Matessa, it is
// asked directly, from inside its own container.
const there = (method, path, body, headers = {}) => {
  const args = ["compose", "--project-directory", `${local}..`, "-f", `${local}../compose.yml`, "-f", `${local}../compose.local.yml`,
    "--env-file", `${local}platform.env`, "--profile", "adventure", "exec", "-T", "adventure-app", "curl", "-s", "-o", "/dev/null",
    "-w", "%{http_code}", "-X", method, ...Object.entries({ "X-Tenant-ID": "adventure", ...headers }).flatMap(([k, v]) => ["-H", `${k}: ${v}`])];
  if (body) args.push("-H", "Content-Type: application/json", "--data", JSON.stringify(body));
  return Number(execFileSync("docker", [...args, `http://localhost:8080${path}`], { encoding: "utf8" }).trim());
};
r = there("GET", "/api/products?size=1", null, { "X-Tenant-ID": "matessa" });
check("the second store's app refuses calls made for Matessa", r === 400, r);
const foreign = there("GET", "/api/users/me", null, { Authorization: `Bearer ${shopper.jar.mt_access ?? "none"}` });
check("a Matessa token is refused by the second store (403, as the contract says)", foreign === 403, `${foreign} ${shopper.jar.mt_access ? "token" : "no token"}`);
r = await browser("adventure")("GET", image ?? "/media/none");
check("a Matessa image is not served by the second store", r.status === 404, r.status);
check("a Matessa account does not exist at the second store", there("POST", "/api/auth/login", { email, password }) === 401);
check("the second store has its own admin, and the Matessa admin cannot sign in there",
  there("POST", "/api/auth/login", { email: read("adventure").ADMIN_EMAIL, password: read("adventure").ADMIN_PASSWORD }) === 200
  && there("POST", "/api/auth/login", { email: read("matessa").ADMIN_EMAIL, password: read("matessa").ADMIN_PASSWORD }) === 401);

// ---------- limits and lock
const locked = browser("matessa");
for (let i = 0; i < 5; i++) await locked("POST", "/api/session/login", { email, password: secret() });
r = await locked("POST", "/api/session/login", { email, password });
check("five wrong passwords lock the account, even for the right one", r.status === 401 && r.json.message === "Invalid email or password.", r.status);
r = await browser("matessa")("POST", "/api/session/login", { email: guestEmail, password });
check("the same message for an unknown email", r.status === 401 && r.json.message === "Invalid email or password.", r.status);
const crowd = visitor(); const made = [];
for (let i = 0; i < 6; i++) {
  made.push((await browser("matessa", crowd)("POST", "/api/session/register", { email: `crowd-${i}-${tag}@example.com`, password: secret(), firstName: "A", lastName: "B" }, { "x-forwarded-for": visitor(), "x-real-ip": visitor() })).status);
}
check("sign-ups limited by the address Cloudflare reports, not the one claimed", made.slice(0, 5).every((s) => s === 201) && made[5] === 429, made.join(","));
r = await browser("matessa")("POST", "/api/session/register", { email: `free-${tag}@example.com`, password: secret(), firstName: "A", lastName: "B" });
check("another address is not affected", r.status === 201, r.status);
r = await browser("matessa")("POST", "/api/bff/api/subscribers", { email: `news-${tag}@example.com` });
check("newsletter sign-up gives no code", r.status === 201 && r.json?.couponCode === null, r.status);
r = await browser("matessa")("POST", "/api/bff/api/subscribers", { email: `news-${tag}@example.com` });
check("a repeat gets the same answer", r.status === 201 && r.json?.couponCode === null, r.status);

await boss("DELETE", `/api/bff/api/products/${product}`);
await boss("DELETE", `/api/bff/api/categories/${category}`);
const ok = failures === 0 && count === EXPECTED;
console.log(`${ok ? "ALL OK, " : ""}${count - failures} of ${count} passed${count === EXPECTED ? "" : `, expected ${EXPECTED} checks`}`);
process.exit(ok ? 0 : 1);
