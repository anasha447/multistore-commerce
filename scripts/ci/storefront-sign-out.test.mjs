// What a sign-out leaves behind in the browser, and what a failed one answers. Runs the real file of both stores:
// node --test scripts/ci/storefront-sign-out.test.mjs (Node 22.18 or newer, nothing to install)
import assert from "node:assert/strict";
import { test } from "node:test";

for (const store of ["frontend", "second-frontend"]) {
  const { signOut, isOwnForm } = await import(`../../${store}/lib/session/signOut.ts`);

  const browser = (fetch) => {
    const kept = new Map([["checkout:form", "{}"], ["checkout:placed", "{}"], ["checkout:idempotency", "{}"], ["loader-seen", "1"]]);
    globalThis.sessionStorage = {
      get length() {
        return kept.size;
      },
      key: (i) => [...kept.keys()][i] ?? null,
      removeItem: (key) => kept.delete(key),
    };
    globalThis.fetch = fetch;
    return kept;
  };

  test(`${store}: a sign-out forgets the checkout details`, async () => {
    const kept = browser(async () => new Response("{}"));
    assert.equal(await signOut(), true);
    assert.deepEqual([...kept.keys()], ["loader-seen"]);
  });

  test(`${store}: a failed sign-out says so`, async () => {
    browser(async () => new Response("{}", { status: 503 }));
    assert.equal(await signOut(), false);
    browser(async () => Promise.reject(new TypeError("offline")));
    assert.equal(await signOut(), false);
  });

  test(`${store}: a saved form is only for whoever typed it`, () => {
    const mira = { fullName: "Mira Das", email: "mira@example.com" };
    assert.equal(isOwnForm(mira, "mira@example.com"), true);
    assert.equal(isOwnForm(mira, "ravi@example.com"), false);
    assert.equal(isOwnForm(mira, null), false);
    assert.equal(isOwnForm({ fullName: "Mira Das" }, "mira@example.com"), true, "a guest who signs in halfway keeps the form");
    assert.equal(isOwnForm({ fullName: "Mira Das" }, null), true);
  });
}
