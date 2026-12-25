import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { test } from 'node:test';

const HOME = '<!DOCTYPE html><html></html>';
const PRODUCTS = '{"content":[],"page":{}}';

async function run(answer, env = {}) {
  const asked = [];
  const server = createServer((req, res) => {
    asked.push(req.url);
    const a = answer(req.url, asked.length);
    res.writeHead(a.status ?? 200, a.headers ?? {}).end(a.body ?? (req.url.startsWith('/api/') ? PRODUCTS : HOME));
  });
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  const child = spawn(process.execPath, ['scripts/ci/check-live.mjs'], {
    env: { ...process.env, SCHEME: 'http', DOMAINS: `127.0.0.1:${server.address().port}`, TRIES: '3', WAIT_MS: '10', ...env },
  });
  let out = '';
  child.stdout.on('data', (d) => (out += d));
  const code = await new Promise((r) => child.on('close', r));
  server.close();
  return { code, out, asked };
}

test('both pages answer: passes, and asks past the kept copy', async () => {
  const r = await run(() => ({}));
  assert.equal(r.code, 0);
  assert.equal(r.asked.length, 2);
  assert.ok(r.asked.every((u) => /[?&]look=\d+/.test(u)));
});

test('a shop that comes back after a moment passes', async () => {
  const r = await run((_, n) => (n === 1 ? { status: 502 } : {}));
  assert.equal(r.code, 0);
});

test('a shop that stays down fails', async () => {
  const r = await run(() => ({ status: 502 }));
  assert.equal(r.code, 1);
  assert.match(r.out, /::error::.*HTTP 502/);
});

test('a storefront without its backend fails', async () => {
  const r = await run((url) => (url.startsWith('/api/') ? { body: '{"status":503}' } : {}));
  assert.equal(r.code, 1);
  assert.match(r.out, /products.*not with the page it should/);
});

test('nobody listens: fails', async () => {
  const r = await run(() => ({}), { DOMAINS: '127.0.0.1:1' });
  assert.equal(r.code, 1);
});

test("Cloudflare's question to a robot only warns", async () => {
  const r = await run(() => ({ status: 403, headers: { 'cf-mitigated': 'challenge' } }));
  assert.equal(r.code, 0);
  assert.match(r.out, /::warning::/);
});

test('no domain only warns', async () => {
  const r = await run(() => ({}), { DOMAINS: ' ' });
  assert.equal(r.code, 0);
  assert.match(r.out, /::warning::/);
});
