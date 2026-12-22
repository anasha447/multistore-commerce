// The two storefronts' checks on where a login may lead and which API paths the browser may reach.
// Runs the real files of both stores: node --test scripts/ci/storefront-guards.test.mjs (Node 22.18 or newer, nothing to install)
import assert from "node:assert/strict";
import { registerHooks } from "node:module";
import { test } from "node:test";

// guard.ts imports Next only for its answers, which these tests do not use
registerHooks({
  resolve: (name, context, next) =>
    name === "next/server"
      ? { url: "data:text/javascript,export class NextResponse {}", shortCircuit: true }
      : next(name, context),
});

const SITE = "https://shop.example";
const GATEWAY = "http://app:8080";

for (const store of ["frontend", "second-frontend"]) {
  const { safeNext } = await import(`../../${store}/lib/utils/safeNext.ts`);
  const { allowedGatewayPath } = await import(`../../${store}/lib/server/guard.ts`);

  test(`${store}: a login never leads to another site`, () => {
    const hosts = ["evil.example", "evil.example/login?x=1"];
    const prefixes = ["//", "///", "/.//", "/..//", "/././/", "/a/..//", "/%2e//", "/%2E%2e//", "/a/%2e%2e//", "/\\", "/.\\/", "\\\\", "/\t/",
      "https://", "https:", "javascript:"];
    for (const next of prefixes.flatMap((p) => hosts.map((h) => p + h))) {
      const dest = safeNext(next);
      assert.ok(dest === null || new URL(dest, SITE).origin === SITE, `${JSON.stringify(next)} leads to ${dest}`);
    }
  });

  test(`${store}: normal destinations still work`, () => {
    for (const next of ["/", "/account", "/checkout?coupon=MATE15", "/admin/orders?page=2#top", "/shop?next=//x"]) {
      assert.equal(safeNext(next), next);
    }
    assert.equal(safeNext(null), null);
    assert.equal(safeNext(""), null);
  });

  // Next decodes each segment once before the guard sees it, as here
  const reached = (path) => {
    const allowed = allowedGatewayPath(path.split("/").map(decodeURIComponent));
    return allowed && new URL(GATEWAY + allowed).pathname;
  };

  test(`${store}: the browser cannot leave the listed API areas`, () => {
    const ups = ["..", "%2e%2e", "%252e%252e", "%252E%252e", ".%252e", "%252e.", "%25252e%25252e", "x%2f..%2f..", "x%252f.."];
    for (const up of ups) {
      for (const target of ["auth/login", "admin/users"]) {
        assert.equal(reached(`api/products/${up}/${target}`), null, `${up}/${target}`);
      }
      assert.equal(reached(`api/products/${up}/${up}/actuator/health`), null, up);
    }
    for (const path of ["api/auth/login", "actuator/health", "internal/x", "api/productsx", "api/products/1%3Fa=b", "api/products/1%23x"]) {
      assert.equal(reached(path), null, path);
    }
  });

  test(`${store}: the calls the shop makes still pass`, () => {
    for (const path of ["api/products", "api/products/slug/masala-mate", "api/orders/by-number/MA261117-7K3QXD",
      "api/users/me/addresses/1234567890123456", "api/admin/users"]) {
      assert.equal(reached(path), `/${path}`);
    }
  });
}
