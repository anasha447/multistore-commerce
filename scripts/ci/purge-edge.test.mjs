// purge-edge.mjs against a stand-in Cloudflare API: what it clears, and that it never fails a release.
//   node --test scripts/ci/purge-edge.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { execFile } from 'node:child_process';
import { resolve } from 'node:path';

const script = resolve('scripts/ci/purge-edge.mjs');

// answers each request with the next of `replies` (status, body), the last one again when they run out
async function standIn(replies) {
  const calls = [];
  const server = createServer((req, res) => {
    let body = '';
    req.on('data', (c) => (body += c));
    req.on('end', () => {
      calls.push({ url: req.url, auth: req.headers.authorization, body: JSON.parse(body || '{}') });
      const [status, reply] = replies[Math.min(calls.length, replies.length) - 1];
      res.writeHead(status, { 'content-type': 'application/json' }).end(JSON.stringify(reply));
    });
  });
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  return { calls, api: `http://127.0.0.1:${server.address().port}`, close: () => server.close() };
}

function run(env) {
  return new Promise((done) => {
    execFile(process.execPath, [script], { env: { PATH: process.env.PATH, RETRY_MS: '10', ...env } },
      (error, stdout, stderr) => done({ code: error ? error.code : 0, out: stdout + stderr }));
  });
}

const zones = {
  MATESSA_ZONE_ID: 'zone-m', MATESSA_DOMAIN: 'matessa.example',
  ADVENTURE_ZONE_ID: 'zone-a', ADVENTURE_DOMAIN: 'adventure.example',
};
const ok = [200, { success: true, errors: [], result: { id: 'x' } }];

test('each released storefront clears its own host in its own zone', async () => {
  const cf = await standIn([ok]);
  try {
    const r = await run({ ...zones, CF_API: cf.api, CLOUDFLARE_PURGE_TOKEN: 't0ken', PARTS: 'backend matessa-web adventure-web' });
    assert.equal(r.code, 0, r.out);
    assert.deepEqual(cf.calls.map((c) => [c.url, c.body]), [
      ['/zones/zone-m/purge_cache', { hosts: ['matessa.example'] }],
      ['/zones/zone-a/purge_cache', { hosts: ['adventure.example'] }],
    ]);
    assert.ok(cf.calls.every((c) => c.auth === 'Bearer t0ken'));
    assert.match(r.out, /cleared Cloudflare's copies of matessa.example/);
    assert.doesNotMatch(r.out, /t0ken/, 'the token is never printed');
  } finally { cf.close(); }
});

test('only the storefront that was released is cleared', async () => {
  const cf = await standIn([ok]);
  try {
    const r = await run({ ...zones, CF_API: cf.api, CLOUDFLARE_PURGE_TOKEN: 't', PARTS: 'adventure-web' });
    assert.equal(r.code, 0, r.out);
    assert.deepEqual(cf.calls.map((c) => c.url), ['/zones/zone-a/purge_cache']);
  } finally { cf.close(); }
});

test('a backend release clears nothing', async () => {
  const cf = await standIn([ok]);
  try {
    const r = await run({ ...zones, CF_API: cf.api, CLOUDFLARE_PURGE_TOKEN: 't', PARTS: 'backend' });
    assert.equal(r.code, 0, r.out);
    assert.equal(cf.calls.length, 0);
  } finally { cf.close(); }
});

test('without a token the step is skipped with a message', async () => {
  const cf = await standIn([ok]);
  try {
    const r = await run({ ...zones, CF_API: cf.api, PARTS: 'matessa-web' });
    assert.equal(r.code, 0, r.out);
    assert.equal(cf.calls.length, 0);
    assert.match(r.out, /::notice::CLOUDFLARE_PURGE_TOKEN is not set/);
  } finally { cf.close(); }
});

test('a refused clearing is a warning, not a failure, and the next store is still cleared', async () => {
  const cf = await standIn([[403, { success: false, errors: [{ code: 10000, message: 'Authentication error' }] }], ok]);
  try {
    const r = await run({ ...zones, CF_API: cf.api, CLOUDFLARE_PURGE_TOKEN: 't', PARTS: 'matessa-web adventure-web' });
    assert.equal(r.code, 0, r.out);
    assert.match(r.out, /::warning::clearing matessa.example failed \(10000 Authentication error\)/);
    assert.equal(cf.calls.length, 2, 'a refusal is not tried again');
    assert.match(r.out, /cleared Cloudflare's copies of adventure.example/);
  } finally { cf.close(); }
});

test('a server error is tried once more', async () => {
  const cf = await standIn([[500, {}], ok]);
  try {
    const r = await run({ ...zones, CF_API: cf.api, CLOUDFLARE_PURGE_TOKEN: 't', PARTS: 'matessa-web' });
    assert.equal(r.code, 0, r.out);
    assert.equal(cf.calls.length, 2);
    assert.match(r.out, /cleared Cloudflare's copies of matessa.example/);
  } finally { cf.close(); }
});

test('an API that cannot be reached is a warning', async () => {
  const r = await run({ ...zones, CF_API: 'http://127.0.0.1:1', CLOUDFLARE_PURGE_TOKEN: 't', PARTS: 'matessa-web' });
  assert.equal(r.code, 0, r.out);
  assert.match(r.out, /::warning::clearing matessa.example failed/);
});

test('a store without its zone or domain is a warning', async () => {
  const cf = await standIn([ok]);
  try {
    const r = await run({ MATESSA_ZONE_ID: 'zone-m', CF_API: cf.api, CLOUDFLARE_PURGE_TOKEN: 't', PARTS: 'matessa-web' });
    assert.equal(r.code, 0, r.out);
    assert.equal(cf.calls.length, 0);
    assert.match(r.out, /::warning::MATESSA_ZONE_ID or MATESSA_DOMAIN is not set/);
  } finally { cf.close(); }
});

test('a value pasted with a line break still works', async () => {
  const cf = await standIn([ok]);
  try {
    const r = await run({ MATESSA_ZONE_ID: ' zone-m\n', MATESSA_DOMAIN: 'matessa.example\n', CF_API: cf.api,
      CLOUDFLARE_PURGE_TOKEN: 't\n', PARTS: 'matessa-web' });
    assert.equal(r.code, 0, r.out);
    assert.deepEqual(cf.calls.map((c) => [c.url, c.auth, c.body]),
      [['/zones/zone-m/purge_cache', 'Bearer t', { hosts: ['matessa.example'] }]]);
  } finally { cf.close(); }
});
