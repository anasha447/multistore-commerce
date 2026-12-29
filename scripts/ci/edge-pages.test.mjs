// Which pages Caddy marks for Cloudflare to keep (ADR-0025): the real deploy/Caddyfile in front of stand-in servers.
// Needs Docker: node --test scripts/ci/edge-pages.test.mjs
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { request } from "node:http";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { after, before, test } from "node:test";
import { fileURLToPath } from "node:url";

const IMAGE = "caddy:2.11-alpine@sha256:003a97808e781aa9f7e75cc2f43d34d461099031faf5e20faefb9f61126836f0";
const MARK = "cloudflare-cdn-cache-control";
const id = `edge-test-${process.pid}`;
const dir = mkdtempSync(join(tmpdir(), "edge-"));
const docker = (...args) => execFileSync("docker", args, { encoding: "utf8", stdio: ["ignore", "pipe", "pipe"] }).trim();
let port;

// One stand-in storefront for both stores. Matessa's app is ready, Adventure's says it is not.
const STAND_INS = `{
	admin off
	auto_https off
}
(web) {
	header Cache-Control "private, no-cache, no-store, max-age=0, must-revalidate"
	header Seen-Host {http.request.header.X-Forwarded-Host}
	header Seen-Accept {http.request.header.Accept}
	respond /product/gone 404
	respond /assets/gone.webp 404
	respond /product/broken 500
	respond /product/moved 307
	header /about Cloudflare-CDN-Cache-Control "public, max-age=9999"
	header /cart Cloudflare-CDN-Cache-Control "public, max-age=9999"
	respond "page" 200
}
:3100 {
	import web
}
:3000 {
	import web
}
`;

const get = (path, headers = {}, { host = "m.example", method = "GET" } = {}) => new Promise((resolve, reject) => {
  const req = request({ host: "127.0.0.1", port, path, method, headers: { host, "cf-connecting-ip": "198.51.100.7", ...headers } }, (res) => {
    let body = "";
    res.on("data", (c) => { body += c; });
    res.on("end", () => resolve({ status: res.statusCode, mark: res.headers[MARK], headers: res.headers, body }));
  });
  req.on("error", reject);
  req.end();
});

before(async () => {
  writeFileSync(join(dir, "web"), STAND_INS);
  writeFileSync(join(dir, "ready"), "{\n\tadmin off\n}\n:8081 {\n\trespond /actuator/health/readiness 200\n\trespond 404\n}\n");
  writeFileSync(join(dir, "unready"), "{\n\tadmin off\n}\n:8081 {\n\trespond 503\n}\n");
  docker("network", "create", id);
  const run = (name, file, ...args) => docker("run", "-d", "--rm", "--name", `${id}-${name}`, "--network", id,
    "-v", `${file}:/etc/caddy/Caddyfile:ro`, ...args, IMAGE);
  run("web", join(dir, "web"), "--network-alias", "matessa-web", "--network-alias", "adventure-web");
  run("ready", join(dir, "ready"), "--network-alias", "matessa-app");
  run("unready", join(dir, "unready"), "--network-alias", "adventure-app");
  run("caddy", fileURLToPath(new URL("../../deploy/Caddyfile", import.meta.url)),
    "-e", "MATESSA_DOMAIN=m.example", "-e", "ADVENTURE_DOMAIN=a.example", "-p", "127.0.0.1::80");
  port = Number(docker("port", `${id}-caddy`, "80").split(/\r?\n/)[0].split(":").pop());
  for (let i = 0; i < 40; i++) {
    if ((await get("/shop").catch(() => null))?.mark) return;
    await new Promise((done) => setTimeout(done, 250));
  }
});

after(() => {
  for (const name of ["caddy", "web", "ready", "unready"]) {
    try { docker("rm", "-f", `${id}-${name}`); } catch { /* already gone */ }
  }
  docker("network", "rm", id);
  rmSync(dir, { recursive: true, force: true });
});

test("public pages are marked for a minute, and browsers are still told not to keep them", async () => {
  for (const path of ["/", "/shop", "/shop?category=1234567890123456&page=2", "/product/masala-mate", "/about", "/contact", "/what-is-mate",
    "/privacy-policy", "/privacy", "/shipping-returns"]) {
    const r = await get(path);
    assert.equal(r.status, 200, path);
    assert.equal(r.mark, "public, max-age=60", path);
    assert.match(r.headers["cache-control"], /private.*no-store/, path);
  }
});

test("everything else is never marked, even when the storefront asks for it", async () => {
  for (const path of ["/cart", "/checkout", "/account", "/account/profile", "/orders", "/orders/MA1", "/order-confirmed", "/wishlist", "/track",
    "/login", "/search?q=mate", "/admin", "/admin/orders", "/api/session/me", "/api/bff/api/products", "/nothing", "/shop/x", "/product",
    "/product/../account", "/product/%2e%2e/account", "/product/..%2faccount"]) {
    assert.equal((await get(path)).mark, undefined, path);
  }
});

test("both storefronts' own pictures are kept for a day, a missing one is not", async () => {
  for (const [host, paths] of [
    ["m.example", ["/brand/logo.webp", "/brand/pack/mint.webp", "/wim/step-1.mp4", "/icon.png"]],
    ["a.example", ["/assets/hero.webp", "/flight/a.webp", "/home/a.webp", "/logo/a.webp", "/memories/a.webp", "/about/a.webp", "/size-guides/a.webp"]],
  ]) {
    for (const path of paths) {
      assert.equal((await get(path, {}, { host })).headers["cache-control"], "public, max-age=86400, stale-while-revalidate=604800", path);
    }
  }
  const gone = await get("/assets/gone.webp");
  assert.equal(gone.status, 404);
  assert.match(gone.headers["cache-control"], /no-store/, "a missing picture may appear with the next release");
  assert.match((await get("/about")).headers["cache-control"], /no-store/, "the page of the same name stays a page");
});

test("a resized picture is always asked for as WebP, so the one kept copy can be transparent", async () => {
  const picture = "/_next/image?url=%2Fbrand%2Flogo.webp&w=384&q=75";
  for (const host of ["m.example", "a.example"]) {
    for (const headers of [{}, { accept: "*/*" }, { accept: "image/png,image/jpeg" }, { accept: "image/avif,image/webp,*/*" }]) {
      assert.equal((await get(picture, headers, { host })).headers["seen-accept"], "image/webp", `${host} ${headers.accept}`);
    }
  }
  assert.equal((await get("/shop", { accept: "text/html" })).headers["seen-accept"], "text/html", "pages keep their own");
});

test("a visitor with a session is never marked", async () => {
  for (const cookie of ["mt_access=a", "mt_refresh=a", "ad_access=a", "ad_refresh=a", "theme=dark; mt_refresh=a; x=1", "x=1;mt_access=a"]) {
    for (const path of ["/", "/shop", "/product/masala-mate"]) {
      assert.equal((await get(path, { cookie })).mark, undefined, `${path} ${cookie}`);
    }
  }
  assert.equal((await get("/shop", { cookie: ["theme=dark", "mt_access=a"] })).mark, undefined, "two Cookie headers");
  assert.ok((await get("/shop", { cookie: "theme=dark" })).mark, "other cookies do not matter");
});

test("only a 200 is marked, and only for GET", async () => {
  for (const [path, status] of [["/product/gone", 404], ["/product/broken", 500], ["/product/moved", 307]]) {
    const r = await get(path);
    assert.equal(r.status, status, path);
    assert.equal(r.mark, undefined, path);
  }
  for (const method of ["POST", "PUT", "DELETE", "HEAD"]) assert.equal((await get("/shop", {}, { method })).mark, undefined, method);
});

test("a menu preload and a full page are never kept under each other's address", async () => {
  assert.ok((await get("/shop?_rsc=abc", { rsc: "1" })).mark, "a preload at a preload's address");
  assert.equal((await get("/shop", { rsc: "1" })).mark, undefined, "a preload at the page's address");
  assert.equal((await get("/shop?_rsc=abc")).mark, undefined, "a page at a preload's address");
  assert.equal((await get("/shop?_rsc=", { rsc: "1" })).mark, undefined, "an empty preload key");
});

test("a visitor cannot put another host into a page that is kept", async () => {
  assert.equal((await get("/shop", { "x-forwarded-host": "evil.example" })).headers["seen-host"], "m.example");
});

test("while the app is not ready, pages are served but not marked", async () => {
  const r = await get("/shop", {}, { host: "a.example" });
  assert.deepEqual([r.status, r.body, r.mark], [200, "page", undefined]);
});

// last: it stops Matessa's stand-in app
test("while the app does not answer at all, pages are served but not marked", async () => {
  docker("rm", "-f", `${id}-ready`);
  for (const path of ["/", "/shop"]) {
    const r = await get(path);
    assert.deepEqual([r.status, r.body, r.mark], [200, "page", undefined], path);
  }
  assert.equal((await get("/product/gone")).status, 404, "the storefront's own status is kept");
});
