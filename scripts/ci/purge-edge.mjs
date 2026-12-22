// After a release: clears Cloudflare's copies of each store whose storefront was released (ADR-0025, #279).
// Old pages name script files that a new storefront no longer has, so they must not be served again.
//   PARTS="matessa-web adventure-web" node scripts/ci/purge-edge.mjs
// Reads CLOUDFLARE_PURGE_TOKEN (a token with Cache Purge only), MATESSA_ZONE_ID, MATESSA_DOMAIN, ADVENTURE_ZONE_ID,
// ADVENTURE_DOMAIN. Never fails the release: a missing token skips the step, a failed clearing is a warning,
// and Cloudflare's copies then expire on their own within a minute or two.
const api = process.env.CF_API ?? 'https://api.cloudflare.com/client/v4';
// pasted values often end with a line break
const token = (process.env.CLOUDFLARE_PURGE_TOKEN ?? '').trim();
const parts = (process.env.PARTS ?? '').split(/\s+/).filter(Boolean);
const stores = { 'matessa-web': 'MATESSA', 'adventure-web': 'ADVENTURE' };

const notice = (m) => console.log(`::notice::${m}`);
const warning = (m) => console.log(`::warning::${m}`);

async function purge(zone, domain) {
  for (let attempt = 1; ; attempt++) {
    try {
      const res = await fetch(`${api}/zones/${encodeURIComponent(zone)}/purge_cache`, {
        method: 'POST',
        headers: { authorization: `Bearer ${token}`, 'content-type': 'application/json' },
        body: JSON.stringify({ hosts: [domain] }),
        signal: AbortSignal.timeout(15_000),
      });
      const body = await res.json().catch(() => ({}));
      if (res.ok && body.success) return null;
      const why = (body.errors ?? []).map((e) => `${e.code} ${e.message}`).join('; ') || `HTTP ${res.status}`;
      if (attempt >= 2 || (res.status >= 400 && res.status < 500 && res.status !== 429)) return why;
    } catch (e) {
      if (attempt >= 2) return e.name === 'TimeoutError' ? 'no answer in 15 s' : e.message;
    }
    await new Promise((r) => setTimeout(r, Number(process.env.RETRY_MS ?? 3000)));
  }
}

const released = parts.filter((p) => stores[p]);
if (!released.length) {
  console.log('no storefront in this release: nothing to clear');
} else if (!token) {
  notice('CLOUDFLARE_PURGE_TOKEN is not set: Cloudflare keeps its copies until they expire (a minute or two)');
} else {
  for (const part of released) {
    const store = stores[part];
    const zone = (process.env[`${store}_ZONE_ID`] ?? '').trim();
    const domain = (process.env[`${store}_DOMAIN`] ?? '').trim();
    if (!zone || !domain) {
      warning(`${store}_ZONE_ID or ${store}_DOMAIN is not set: ${part}'s copies were not cleared`);
      continue;
    }
    const failed = await purge(zone, domain);
    if (failed) warning(`clearing ${domain} failed (${failed}); its copies expire on their own within a minute or two`);
    else console.log(`cleared Cloudflare's copies of ${domain}`);
  }
}
