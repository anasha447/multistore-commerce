// deploy.sh with a stand-in compose and docker: which services move, when a backup runs, and the rollback.
//   node --test scripts/ci/deploy.test.mjs        (needs bash)
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, readFileSync, writeFileSync, chmodSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';

const script = resolve('deploy/deploy.sh');
const digest = (c) => `@sha256:${c.repeat(64)}`;
const img = (name, c) => `ghcr.io/o/${name}${digest(c)}`;
const OLD = { backend: img('shop-backend', 'a'), matessa: img('matessa-web', 'a'), adventure: img('adventure-web', 'a') };

// The stand-in compose writes each call to calls.log. A check through Caddy fails while any image in
// platform.env is the one named in BAD.
const fakeCompose = `#!/bin/bash
echo "$*" >> "$DIR/calls.log"
case $1 in
  ps) printf '%s\\n' $RUNNING ;;
  exec) [[ -n \${BAD:-} ]] && grep -q "=$BAD$" "$DIR/platform.env" && exit 1; exit 0 ;;
esac
exit 0
`;
const fakeDocker = `#!/bin/bash
echo "docker $*" >> "$DIR/calls.log"
`;

function run(args, { running = 'caddy matessa-app matessa-web', bad = '' } = {}) {
  const dir = mkdtempSync(join(tmpdir(), 'deploy-'));
  try {
    writeFileSync(join(dir, 'platform.env'), [
      `MATESSA_APP_IMAGE=${OLD.backend}`, `ADVENTURE_APP_IMAGE=${OLD.backend}`,
      `MATESSA_WEB_IMAGE=${OLD.matessa}`, `ADVENTURE_WEB_IMAGE=${OLD.adventure}`,
      'MATESSA_DOMAIN=m.example', 'ADVENTURE_DOMAIN=a.example', ''].join('\n'));
    writeFileSync(join(dir, 'compose'), fakeCompose);
    writeFileSync(join(dir, 'docker'), fakeDocker);
    chmodSync(join(dir, 'compose'), 0o755);
    chmodSync(join(dir, 'docker'), 0o755);
    writeFileSync(join(dir, 'calls.log'), '');
    const toBash = (p) => p.replace(/\\/g, '/').replace(/^([A-Za-z]):/, (_, d) => `/${d.toLowerCase()}`);
    const d = process.platform === 'win32' ? toBash(dir) : dir;
    const out = spawnSync('bash', ['-c', `PATH="${d}:$PATH" exec bash "$0" "$@"`, toBash(script), ...args], {
      encoding: 'utf8',
      env: { ...process.env, DIR: d, RUNNING: running, BAD: bad, CHECK_TRIES: '1',
        PLATFORM_ENV: `${d}/platform.env`, COMPOSE: `${d}/compose` },
    });
    const env = Object.fromEntries(readFileSync(join(dir, 'platform.env'), 'utf8').trim().split('\n').map((l) => l.split('=')));
    const calls = readFileSync(join(dir, 'calls.log'), 'utf8').trim().split('\n').filter(Boolean);
    return { status: out.status, output: out.stdout + out.stderr, env, calls };
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}
const ups = (calls) => calls.filter((c) => c.startsWith('up ')).map((c) => c.split(' ').at(-1));

test('a storefront release moves only that storefront, with no backup', () => {
  const web = img('matessa-web', 'b');
  const r = run([`matessa-web=${web}`]);
  assert.equal(r.status, 0, r.output);
  assert.deepEqual(ups(r.calls), ['matessa-web']);
  assert.ok(!r.calls.some((c) => c.startsWith('run ')), 'no backup');
  assert.equal(r.env.MATESSA_WEB_IMAGE, web);
  assert.equal(r.env.MATESSA_APP_IMAGE, OLD.backend);
  assert.equal(r.env.ADVENTURE_WEB_IMAGE, OLD.adventure);
});

test('a backend release backs up, moves every running store, and leaves the storefronts', () => {
  const app = img('shop-backend', 'b');
  const r = run([`backend=${app}`], { running: 'caddy matessa-app adventure-app matessa-web adventure-web' });
  assert.equal(r.status, 0, r.output);
  assert.ok(r.calls.some((c) => c.startsWith('run --rm -T backup once')));
  assert.deepEqual(ups(r.calls), ['matessa-app', 'adventure-app']);
  assert.equal(r.env.MATESSA_WEB_IMAGE, OLD.matessa);
});

test('backend goes first, then the storefronts', () => {
  const r = run([`adventure-web=${img('adventure-web', 'c')}`, `backend=${img('shop-backend', 'c')}`, `matessa-web=${img('matessa-web', 'c')}`],
    { running: 'caddy matessa-app adventure-app matessa-web adventure-web' });
  assert.equal(r.status, 0, r.output);
  assert.deepEqual(ups(r.calls), ['matessa-app', 'adventure-app', 'matessa-web', 'adventure-web']);
});

test('a store that is not running gets the image written down, not started', () => {
  const web = img('adventure-web', 'd');
  const r = run([`adventure-web=${web}`]);
  assert.equal(r.status, 0, r.output);
  assert.deepEqual(ups(r.calls), []);
  assert.equal(r.env.ADVENTURE_WEB_IMAGE, web);
});

test('a storefront that fails its check goes back to its previous image, and the release stops', () => {
  const bad = img('matessa-web', 'e');
  const r = run([`matessa-web=${bad}`, `adventure-web=${img('adventure-web', 'e')}`],
    { running: 'caddy matessa-app adventure-app matessa-web adventure-web', bad });
  assert.equal(r.status, 1, r.output);
  assert.equal(r.env.MATESSA_WEB_IMAGE, OLD.matessa);
  assert.equal(r.env.ADVENTURE_WEB_IMAGE, OLD.adventure, 'stopped before Adventure');
  assert.deepEqual(ups(r.calls), ['matessa-web', 'matessa-web']);
  assert.match(r.output, /matessa-web is back on/);
});

test('the same image is not started again', () => {
  const r = run([`matessa-web=${OLD.matessa}`]);
  assert.equal(r.status, 0, r.output);
  assert.deepEqual(ups(r.calls), []);
});

test('a lone image is the backend, as before', () => {
  const app = img('shop-backend', 'f');
  const r = run([app]);
  assert.equal(r.status, 0, r.output);
  assert.equal(r.env.MATESSA_APP_IMAGE, app);
  assert.equal(r.env.MATESSA_WEB_IMAGE, OLD.matessa);
});

test('a tag instead of a digest, or an unknown part, is refused before anything moves', () => {
  for (const args of [['matessa-web=ghcr.io/o/matessa-web:latest'], [`caddy=${img('caddy', 'a')}`], []]) {
    const r = run(args);
    assert.equal(r.status, 2, r.output);
    assert.deepEqual(r.calls, []);
  }
});
