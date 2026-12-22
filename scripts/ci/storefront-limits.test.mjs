// How much one visitor can make a storefront do: session refreshes, request sizes, shared cache entries. Runs the real
// files of both stores: node --test scripts/ci/storefront-limits.test.mjs (Node 22.18 or newer, nothing to install)
import assert from "node:assert/strict";
import { existsSync } from "node:fs";
import { registerHooks } from "node:module";
import { test } from "node:test";

const stub = (code) => ({ url: `data:text/javascript,${encodeURIComponent(code)}`, shortCircuit: true });
let root;
registerHooks({
  resolve(name, context, next) {
    if (name === "next/server") return stub("export class NextResponse {}");
    if (name === "@/lib/api/config") return stub("export const STORE_HEADERS = {}");
    if (name === "../http") return stub("export const http = { get: (path, options) => ({ path, ...options }) }");
    // the catalog's own calls are replaced: the test looks at what is asked
    if (name === "@/lib/api") return stub("export const api = globalThis.testApi");
    if (name.startsWith("@/")) return next(new URL(`${name.slice(2)}.ts`, root).href, context);
    if (name.startsWith("./") && !name.endsWith(".ts")) {
      const file = new URL(`${name}.ts`, context.parentURL);
      if (existsSync(file)) return next(file.href, context);
    }
    return next(name, context);
  },
});

const TOKEN = "a".repeat(43);
const json = (status, body = {}) => new Response(JSON.stringify(body), { status });

for (const store of ["frontend", "second-frontend"]) {
  root = new URL(`../../${store}/`, import.meta.url);
  const { refreshTokens } = await import(`../../${store}/lib/session/cookies.ts`);
  const { productsApi } = await import(`../../${store}/lib/api/endpoints/products.ts`);
  const limits = await import(`../../${store}/lib/server/limits.ts`);

  test(`${store}: a made-up refresh cookie never reaches the backend`, async () => {
    let calls = 0;
    globalThis.fetch = async () => (calls++, json(401));
    for (const bad of ["x", "a".repeat(42), "a".repeat(44), "a".repeat(42) + "=", "a".repeat(42) + "\n", "a".repeat(9000)]) {
      assert.equal(await refreshTokens(bad, null), "refused");
    }
    assert.equal(calls, 0);
    assert.equal(await refreshTokens(TOKEN, null), "refused");
    assert.equal(calls, 1);
  });

  test(`${store}: a refresh carries the visitor's address, and a busy backend signs nobody out`, async () => {
    let headers;
    globalThis.fetch = async (_, init) => ((headers = init.headers), json(200, { accessToken: "a", refreshToken: "r" }));
    assert.deepEqual(await refreshTokens(TOKEN, "203.0.113.7"), { accessToken: "a", refreshToken: "r" });
    assert.equal(headers["X-Forwarded-For"], "203.0.113.7");
    await refreshTokens(TOKEN, null);
    assert.equal("X-Forwarded-For" in headers, false);
    for (const status of [429, 500, 503]) {
      globalThis.fetch = async () => json(status);
      assert.equal(await refreshTokens(TOKEN, null), "busy");
    }
    globalThis.fetch = async () => Promise.reject(new TypeError("offline"));
    assert.equal(await refreshTokens(TOKEN, null), "busy");
  });

  test(`${store}: only the first pages of a list are kept`, () => {
    assert.equal(productsApi.list().shared, true);
    assert.equal(productsApi.list({ page: 19 }).shared, true);
    assert.equal(productsApi.list({ page: 20 }).shared, false);
  });

  const post = (body, headers = {}) => new Request("http://shop.example/x", { method: "POST", body, headers, duplex: "half" });
  const chunks = (count) => {
    let sent = 0;
    const body = new ReadableStream({
      pull: (c) => (sent++ < count ? c.enqueue(new Uint8Array(1024)) : c.close()),
    });
    return { body, sent: () => sent };
  };

  test(`${store}: a body is read up to its limit only`, async () => {
    assert.equal((await limits.readBody(post("x".repeat(1024)), 1024)).byteLength, 1024);
    assert.equal(await limits.readBody(post("x".repeat(1025)), 1024), null);
    assert.equal(await limits.readBody(post("x", { "content-length": "99999" }), 1024), null, "as announced");
    const long = chunks(10_000);
    assert.equal(await limits.readBody(post(long.body), 4096), null, "without a length");
    assert.ok(long.sent() < 20, `read ${long.sent()} KB`);
    assert.equal((await limits.readBody(new Request("http://shop.example/x", { method: "POST" }), 1024)).byteLength, 0);
  });

  test(`${store}: a session form is read up to its limit only`, async () => {
    assert.deepEqual(await limits.readJson(post('{"email":"a"}')), { email: "a" });
    for (const bad of ["no json", "null", "[1]", `{"email":"${"x".repeat(300_000)}"}`]) {
      assert.deepEqual(await limits.readJson(post(bad)), {});
    }
  });

  test(`${store}: only a signed-in picture upload may be large`, () => {
    const upload = "/api/products/12/images/upload";
    assert.equal(limits.bodyLimit("POST", upload, TOKEN), limits.MAX_UPLOAD);
    assert.equal(limits.bodyLimit("POST", upload, undefined), limits.MAX_BODY);
    assert.equal(limits.bodyLimit("POST", upload, "x"), limits.MAX_BODY);
    assert.equal(limits.bodyLimit("PUT", upload, TOKEN), limits.MAX_BODY);
    assert.equal(limits.bodyLimit("POST", "/api/cart/price", TOKEN), limits.MAX_BODY);
    assert.equal(limits.bodyLimit("POST", upload + "/x", TOKEN), limits.MAX_BODY);
  });

  test(`${store}: few large uploads at a time`, () => {
    const done = Array.from({ length: limits.PARALLEL_UPLOADS }, () => limits.startUpload());
    assert.ok(done.every(Boolean));
    assert.equal(limits.startUpload(), null);
    done[0]();
    done[0]();
    const again = limits.startUpload();
    assert.ok(again);
    assert.equal(limits.startUpload(), null, "ending twice frees one place");
    [...done.slice(1), again].forEach((end) => end());
  });
}

test("second-frontend: the home grid asks only for pages there are", async () => {
  const asked = [];
  globalThis.testApi = {
    categories: { tree: async () => [{ id: 7, name: "Boots", slug: "boots", description: null, active: true, parentId: null, displayOrder: 0, children: [] }] },
    products: {
      list: async (p) => (p.size > 1 && asked.push(p), { content: [], page: { size: p.size, number: p.page ?? 0, totalElements: 17, totalPages: 3 } }),
    },
  };
  root = new URL("../../second-frontend/", import.meta.url);
  const { loadHomeGearPage } = await import("../../second-frontend/lib/server/gearActions.ts");
  for (const [category, page] of [[8, 0], [7, 3], [7, 999], [7, -1], [7.5, 0], ["7", 0], [null, 0]]) {
    assert.deepEqual((await loadHomeGearPage(category, page)).items, []);
  }
  assert.equal(asked.length, 0);
  await loadHomeGearPage(7, 2);
  assert.equal(asked.length, 1);
});
