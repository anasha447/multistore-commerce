// The admin catalog through the running storefront and app: create, edit, upload, deactivate, and what the
// shop shows for it. Needs the admin's current password in backend/.env (sign-in.mjs keeps it there).
// Prints statuses only, never secrets.
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const WEB = "http://localhost:3100";
const ENV = fileURLToPath(new URL("../../backend/.env", import.meta.url));
const env = Object.fromEntries(readFileSync(ENV, "utf8").split(/\r?\n/).filter((l) => /^\w+=/.test(l)).map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));
let failures = 0;
const check = (name, ok, detail = "") => { if (!ok) failures++; console.log(`${ok ? "ok  " : "FAIL"} ${name} ${detail}`); };

const jar = {};
async function call(method, path, body, raw) {
  const headers = { "sec-fetch-site": "same-origin", cookie: Object.entries(jar).map(([k, v]) => `${k}=${v}`).join("; ") };
  if (body && !raw) headers["content-type"] = "application/json";
  if (raw) headers["content-type"] = raw;
  const r = await fetch(WEB + path, { method, redirect: "manual", headers, body: raw ? body : body ? JSON.stringify(body) : undefined });
  for (const c of r.headers.getSetCookie()) {
    const [pair] = c.split(";"); const i = pair.indexOf("=");
    jar[pair.slice(0, i)] = pair.slice(i + 1);
  }
  const bytes = Buffer.from(await r.arrayBuffer());
  let json = null; try { json = JSON.parse(bytes.toString("utf8")); } catch {}
  return { status: r.status, json, text: bytes.toString("utf8"), bytes, type: r.headers.get("content-type") ?? "", cache: r.headers.get("cache-control") ?? "" };
}

// a 4 x 3 PNG in Matessa green, enough to be decoded and re-encoded
const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAQAAAADCAIAAAA7ljmRAAAAEElEQVR4nGOwi9eFIwacHAC5lwl5yLTigAAAAABJRU5ErkJggg==", "base64");
const tag = Date.now().toString(36);

let r = await call("POST", "/api/session/login", { email: env.ADMIN_EMAIL, password: env.ADMIN_PASSWORD });
check("admin signs in", r.status === 200 && r.json.roles.includes("ADMIN") && !r.json.mustChangePassword, r.status);

r = await call("POST", "/api/bff/api/categories", { name: `Blends ${tag}`, slug: `blends-${tag}`, description: "Smoke test", displayOrder: 0 });
check("category created", r.status === 201, r.status);
const category = r.json?.id;
r = await call("POST", "/api/bff/api/categories", { parentId: category, name: `Tins ${tag}`, slug: `tins-${tag}`, displayOrder: 1 });
check("subcategory created", r.status === 201 && r.json.parentId === category, r.status);
r = await call("POST", "/api/bff/api/categories", { name: "Again", slug: `blends-${tag}`, displayOrder: 0 });
check("same slug refused", r.status === 409, r.status);

r = await call("POST", "/api/bff/api/products", { categoryId: category, name: `Venom Atlas ${tag}`, slug: `venom-${tag}`, description: "Bold and smoky", basePrice: 499.5, brand: "Matessa", stockQuantity: 12 });
check("product created", r.status === 201 && r.json.active, r.status);
const product = r.json?.id;
r = await call("GET", `/api/bff/api/products/${product}/variants`);
check("default variant with its stock", r.status === 200 && r.json.length === 1 && r.json[0].defaultVariant && r.json[0].stockQuantity === 12, `${r.status} ${r.json?.[0]?.sku}`);

r = await call("PUT", `/api/bff/api/products/${product}`, { categoryId: category, name: `Venom Atlas ${tag}`, slug: `venom-${tag}`, description: "Bold, smoky, bright", basePrice: 549, brand: "Matessa" });
check("product edited", r.status === 200 && r.json.basePrice === 549, r.status);
r = await call("POST", `/api/bff/api/products/${product}/variants`, { size: "500g", color: "Black", stockQuantity: 5, restockLevel: 2 });
check("variant added with a generated SKU", r.status === 201 && /^VA[A-Z0-9]*-BLA-500-\d{2,}$/.test(r.json.sku), `${r.status} ${r.json?.sku}`);
const variant = r.json?.id;
r = await call("PUT", `/api/bff/api/variants/${variant}`, { sku: "IGNORED", size: "500g", color: "Black", priceOverride: 599, stockQuantity: 7, restockLevel: 2 });
check("variant stock and price edited, SKU kept", r.status === 200 && r.json.stockQuantity === 7 && r.json.listPrice === 599 && r.json.sku !== "IGNORED", r.status);

const boundary = `----smoke${tag}`;
const form = Buffer.concat([
  Buffer.from(`--${boundary}\r\nContent-Disposition: form-data; name="primary"\r\n\r\ntrue\r\n--${boundary}\r\nContent-Disposition: form-data; name="altText"\r\n\r\nThe tin\r\n`),
  Buffer.from(`--${boundary}\r\nContent-Disposition: form-data; name="file"; filename="tin.png"\r\nContent-Type: image/png\r\n\r\n`),
  PNG, Buffer.from(`\r\n--${boundary}--\r\n`),
]);
r = await call("POST", `/api/bff/api/products/${product}/images/upload`, form, `multipart/form-data; boundary=${boundary}`);
check("image uploaded through the BFF", r.status === 201 && /^\/media\/matessa\/[0-9a-f]{32}\.webp$/.test(r.json?.url) && r.json.primary, `${r.status} ${r.json?.message ?? ""}`);
const imageUrl = r.json?.url;
r = await call("GET", imageUrl);
check("image served as WebP through the storefront", r.status === 200 && r.type.startsWith("image/webp") && r.bytes.subarray(8, 12).toString() === "WEBP", `${r.status} ${r.type}`);
check("image cached for a year", /max-age=31536000/.test(r.cache) && /immutable/.test(r.cache), r.cache);

r = await call("GET", "/shop");
check("shop page lists the new product", r.status === 200 && r.text.includes(`Venom Atlas ${tag}`), r.status);
r = await call("GET", `/product/venom-${tag}`);
check("product page shows it", r.status === 200 && r.text.includes(`Venom Atlas ${tag}`), r.status);
r = await call("GET", "/admin/catalog");
check("admin catalog page shows it", r.status === 200 && r.text.includes(`Venom Atlas ${tag}`), r.status);

r = await call("GET", `/api/bff/api/products?size=20`);
check("newest product first", r.status === 200 && r.json.content[0]?.id === product, r.status);

r = await call("DELETE", `/api/bff/api/products/${product}`);
check("product deactivated", r.status === 204, r.status);
r = await call("GET", `/api/bff/api/products?categoryId=${category}`);
check("gone from the list at once", r.status === 200 && !r.json.content.some((p) => p.id === product), r.status);
r = await call("GET", `/api/bff/api/products/slug/venom-${tag}`);
check("still found by slug, inactive", r.status === 200 && r.json.active === false, r.status);
r = await call("DELETE", `/api/bff/api/categories/${category}`);
check("category deactivated", r.status === 204, r.status);

console.log(failures === 0 ? "ALL OK" : `${failures} FAILED`);
process.exit(failures === 0 ? 0 : 1);
