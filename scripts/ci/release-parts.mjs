// Which parts a release builds, and the record of what was deployed (release.yml).
//   node scripts/ci/release-parts.mjs pick     before the build: writes sha and <part>=true to GITHUB_OUTPUT
//   node scripts/ci/release-parts.mjs record   after a successful deploy: PARTS="backend adventure-web" SHA=<commit>
// A part is released when its folder differs from the commit last deployed for that part, not only from the previous
// merge: GitHub keeps one waiting release, so a release between two others is cancelled, and the next one must bring
// its changes. The record is a GitHub deployment in the environment live-<part>. A part without one is released.
import { execFileSync, spawnSync } from 'node:child_process';
import { appendFileSync } from 'node:fs';

const folders = { backend: 'backend', 'matessa-web': 'frontend', 'adventure-web': 'second-frontend' };
const env = process.env;
const api = `${env.GITHUB_API_URL ?? 'https://api.github.com'}/repos/${env.GITHUB_REPOSITORY}/deployments`;
const git = (...args) => spawnSync('git', args).status;
const words = (s) => (s ?? '').split(/\s+/).filter(Boolean);

async function github(url, body) {
  for (let attempt = 1; ; attempt++) {
    let why;
    try {
      const res = await fetch(url, {
        method: body ? 'POST' : 'GET',
        headers: { authorization: `Bearer ${env.GH_TOKEN}`, accept: 'application/vnd.github+json', 'content-type': 'application/json' },
        body: body && JSON.stringify(body),
        signal: AbortSignal.timeout(15_000),
      });
      if (res.ok) return await res.json();
      why = `HTTP ${res.status}`;
    } catch (e) {
      why = e.message;
    }
    if (attempt >= 3) throw new Error(`GitHub's deployment records: ${why}`);
    await new Promise((r) => setTimeout(r, Number(env.RETRY_MS ?? 3000)));
  }
}

async function lastDeployed(part) {
  for (const d of await github(`${api}?environment=live-${part}&per_page=10`)) {
    const [latest] = await github(`${api}/${d.id}/statuses?per_page=1`);
    if (latest?.state === 'success') return d.sha;
  }
  return null;
}

async function pick() {
  const asked = words(env.ASKED);
  const unknown = asked.filter((p) => !Object.hasOwn(folders, p));
  if (unknown.length) throw new Error(`unknown part: ${unknown.join(' ')}`);
  const manual = env.GITHUB_EVENT_NAME === 'workflow_dispatch';
  const picked = [];
  const summary = [];
  for (const [part, folder] of Object.entries(folders)) {
    let why = null;
    if (manual) {
      if (asked.includes(part)) why = 'asked for';
    } else {
      const base = await lastDeployed(part);
      // CI of an older merge can finish last: its release must not put old code over a newer deploy
      if (base && git('merge-base', '--is-ancestor', 'HEAD', base) === 0) {
        summary.push(`- ${part}: not released, ${base.slice(0, 7)} is live and not older`);
        continue;
      }
      // 0: the same, 1: different, anything else: that commit is not in this history
      const diff = base && git('diff', '--quiet', base, 'HEAD', '--', `${folder}/`);
      if (!base) why = 'no deploy on record';
      else if (diff === 1) why = `changed since ${base.slice(0, 7)}, the version last deployed`;
      else if (diff !== 0) why = `the version last deployed (${base.slice(0, 7)}) is not in this history`;
    }
    if (why) picked.push(part);
    summary.push(`- ${part}: ${why ?? 'not released, no change'}`);
  }
  const sha = execFileSync('git', ['rev-parse', 'HEAD'], { encoding: 'utf8' }).trim();
  appendFileSync(env.GITHUB_OUTPUT, [`sha=${sha}`, ...picked.map((p) => `${p}=true`), ''].join('\n'));
  if (env.GITHUB_STEP_SUMMARY) appendFileSync(env.GITHUB_STEP_SUMMARY, `Parts in this release\n\n${summary.join('\n')}\n`);
  console.log(summary.join('\n'));
}

// The shops already run the new version here, so a failure is a warning: the next release then includes the part again.
async function record() {
  for (const part of words(env.PARTS)) {
    try {
      const { id } = await github(api, {
        ref: env.SHA, environment: `live-${part}`, description: `${part} deployed`, auto_merge: false, required_contexts: [],
      });
      await github(`${api}/${id}/statuses`, { state: 'success' });
      console.log(`recorded ${part} at ${env.SHA.slice(0, 7)}`);
    } catch (e) {
      console.log(`::warning::${part} is deployed but not recorded (${e.message}); the next release includes it again`);
    }
  }
}

const command = { pick, record }[process.argv[2]];
if (!command) {
  console.error('usage: release-parts.mjs pick|record');
  process.exit(2);
}
await command().catch((e) => {
  console.log(`::error::${e.message}`);
  process.exitCode = 1;
});
