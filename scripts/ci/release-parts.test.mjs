// release-parts.mjs in a throwaway git repository, against a stand-in GitHub API.
//   node --test scripts/ci/release-parts.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { execFile, execFileSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';

const script = resolve('scripts/ci/release-parts.mjs');
const all = ['backend', 'matessa-web', 'adventure-web'];

function repository(t) {
  const dir = mkdtempSync(join(tmpdir(), 'release-parts-'));
  t.after(() => rmSync(dir, { recursive: true, force: true }));
  const git = (...a) => execFileSync('git', ['-c', 'user.name=t', '-c', 'user.email=t@example.com', ...a], { cwd: dir, encoding: 'utf8' }).trim();
  git('init', '-q');
  let n = 0;
  const merge = (...folders) => {
    for (const f of folders) {
      mkdirSync(join(dir, f), { recursive: true });
      writeFileSync(join(dir, f, 'file.txt'), String(++n));
    }
    git('add', '-A');
    git('commit', '-q', '-m', folders.join(' '));
    return git('rev-parse', 'HEAD');
  };
  return { dir, git, merge, first: merge('backend', 'frontend', 'second-frontend', 'docs') };
}

// keeps deployments like GitHub does, newest first; `broken` answers every request with a 500
async function github(t, { broken = false } = {}) {
  const deployments = [];
  const server = createServer((req, res) => {
    let raw = '';
    req.on('data', (c) => (raw += c));
    req.on('end', () => {
      const send = (status, body) => res.writeHead(status, { 'content-type': 'application/json' }).end(JSON.stringify(body));
      if (broken) return send(500, {});
      const url = new URL(req.url, 'http://x');
      const id = Number(url.pathname.match(/deployments\/(\d+)\/statuses$/)?.[1]);
      const body = raw ? JSON.parse(raw) : null;
      if (id && body) deployments.find((d) => d.id === id).state = body.state;
      if (id) return send(body ? 201 : 200, body ? {} : [deployments.find((d) => d.id === id)].filter((d) => d.state));
      if (body) {
        deployments.unshift({ id: deployments.length + 1, sha: body.ref, environment: body.environment });
        return send(201, deployments[0]);
      }
      send(200, deployments.filter((d) => d.environment === url.searchParams.get('environment')));
    });
  });
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  t.after(() => server.close());
  const live = (sha, parts = all, state = 'success') => parts.forEach((p) =>
    deployments.unshift({ id: deployments.length + 1, sha, environment: `live-${p}`, state }));
  return { url: `http://127.0.0.1:${server.address().port}`, deployments, live };
}

function run(command, repo, gh, env = {}) {
  const output = join(repo.dir, '.git', 'output');
  writeFileSync(output, '');
  return new Promise((done) => execFile(process.execPath, [script, command], {
    cwd: repo.dir,
    env: { ...process.env, GITHUB_API_URL: gh.url, GITHUB_REPOSITORY: 'o/r', GH_TOKEN: 't', RETRY_MS: '5',
      GITHUB_EVENT_NAME: 'workflow_run', GITHUB_OUTPUT: output, GITHUB_STEP_SUMMARY: '', ASKED: '', ...env },
  }, (error, stdout, stderr) => done({
    code: error ? error.code : 0,
    out: stdout + stderr,
    parts: all.filter((p) => readFileSync(output, 'utf8').includes(`${p}=true\n`)),
    sha: readFileSync(output, 'utf8').match(/^sha=(.*)$/m)?.[1],
  })));
}

test('one merge releases only the part it changed, at its own commit', async (t) => {
  const repo = repository(t), gh = await github(t);
  gh.live(repo.first);
  const head = repo.merge('second-frontend');
  const r = await run('pick', repo, gh);
  assert.deepEqual([r.code, r.parts, r.sha], [0, ['adventure-web'], head], r.out);
});

test('a cancelled release: the next one brings its change', async (t) => {
  const repo = repository(t), gh = await github(t);
  gh.live(repo.first);
  gh.live(repo.merge('backend'), ['backend']);
  repo.merge('frontend');
  repo.merge('second-frontend');
  assert.deepEqual((await run('pick', repo, gh)).parts, ['matessa-web', 'adventure-web']);
});

test('the release of an older merge does not undo a newer deploy, and still brings its own part', async (t) => {
  const repo = repository(t), gh = await github(t);
  gh.live(repo.first);
  const older = repo.merge('frontend');
  gh.live(repo.merge('backend'), ['backend']);
  repo.git('checkout', '-q', older);
  const r = await run('pick', repo, gh);
  assert.deepEqual([r.parts, r.sha], [['matessa-web'], older], r.out);
});

test('nothing to release after a merge of documents only', async (t) => {
  const repo = repository(t), gh = await github(t);
  gh.live(repo.first);
  repo.merge('docs');
  const r = await run('pick', repo, gh);
  assert.deepEqual([r.code, r.parts], [0, []], r.out);
});

test('a deploy that did not succeed does not count', async (t) => {
  const repo = repository(t), gh = await github(t);
  gh.live(repo.first);
  const head = repo.merge('backend');
  gh.live(head, ['backend'], 'failure');
  gh.live(head, ['backend'], null);
  assert.deepEqual((await run('pick', repo, gh)).parts, ['backend']);
});

test('no record, or a commit that is not in this history: the part is released', async (t) => {
  const repo = repository(t), gh = await github(t);
  gh.live(repo.first, ['backend']);
  gh.live('0123456789012345678901234567890123456789', ['matessa-web']);
  assert.deepEqual((await run('pick', repo, gh)).parts, ['matessa-web', 'adventure-web']);
});

test('by hand: exactly the parts asked for; an unknown one stops the release', async (t) => {
  const repo = repository(t), gh = await github(t);
  const by = (ASKED) => run('pick', repo, gh, { GITHUB_EVENT_NAME: 'workflow_dispatch', ASKED });
  assert.deepEqual((await by('adventure-web backend')).parts, ['backend', 'adventure-web']);
  const r = await by('backend shop');
  assert.equal(r.code, 1);
  assert.match(r.out, /unknown part: shop/);
});

test('without the records a release stops instead of guessing', async (t) => {
  const repo = repository(t), gh = await github(t, { broken: true });
  const r = await run('pick', repo, gh);
  assert.deepEqual([r.code, r.parts], [1, []]);
  assert.match(r.out, /::error::.*HTTP 500/);
});

test('a recorded deploy is what the next release compares with', async (t) => {
  const repo = repository(t), gh = await github(t);
  const r = await run('record', repo, gh, { PARTS: ' backend  matessa-web adventure-web', SHA: repo.first });
  assert.equal(r.code, 0, r.out);
  assert.equal(gh.deployments.length, 3);
  assert.deepEqual((await run('pick', repo, gh)).parts, []);
});

test('a deploy that cannot be recorded is a warning, not a failed release', async (t) => {
  const repo = repository(t), gh = await github(t, { broken: true });
  const r = await run('record', repo, gh, { PARTS: 'backend', SHA: repo.first });
  assert.equal(r.code, 0);
  assert.match(r.out, /::warning::backend is deployed but not recorded/);
});
