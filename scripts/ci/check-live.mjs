// After a deploy: opens each shop through Cloudflare, as a customer does. deploy.sh looks from inside the server and
// cannot see a broken tunnel, DNS or Cloudflare rule.
//   DOMAINS="matessa.in adventuredose.in" node scripts/ci/check-live.mjs
// Fails when a shop does not answer. When Cloudflare asks this machine to prove it is human, it can only warn.
const domains = (process.env.DOMAINS ?? '').split(/\s+/).filter(Boolean);
const scheme = process.env.SCHEME ?? 'https';
const tries = Number(process.env.TRIES ?? 6);
const wait = Number(process.env.WAIT_MS ?? 10_000);

const pages = [
  { path: '/', ok: (body) => body.includes('</html>') },
  { path: '/api/bff/api/products?size=1', ok: (body) => Array.isArray(JSON.parse(body).content) },
];

/** null when the page is right, otherwise what is wrong with it. */
async function look(domain, { path, ok }) {
  // a query of its own, so Cloudflare asks the server and does not answer from a kept copy
  const url = `${scheme}://${domain}${path}${path.includes('?') ? '&' : '?'}look=${Date.now()}`;
  try {
    const res = await fetch(url, { signal: AbortSignal.timeout(20_000) });
    const body = await res.text();
    if (res.headers.get('cf-mitigated') === 'challenge') return 'challenge';
    if (res.status !== 200) return `HTTP ${res.status}`;
    return ok(body) ? null : 'answered, but not with the page it should';
  } catch (e) {
    return e.name === 'TimeoutError' ? 'no answer in 20 s' : (e.cause?.code ?? e.message);
  }
}

if (!domains.length) console.log('::warning::no domain is set: nobody looked at the shops from outside');
let failed = false;
for (const domain of domains) {
  for (const page of pages) {
    let wrong;
    for (let i = 1; i <= tries; i++) {
      wrong = await look(domain, page);
      if (!wrong || wrong === 'challenge') break;
      if (i < tries) await new Promise((r) => setTimeout(r, wait));
    }
    const name = `${domain}${page.path}`;
    if (!wrong) console.log(`${name} answers`);
    else if (wrong === 'challenge') console.log(`::warning::${name}: Cloudflare stopped this check, look at it yourself`);
    else {
      failed = true;
      console.log(`::error::${name}: ${wrong}. The new version is on the server: look at the shop, and deploy the old image if needed`);
    }
  }
}
process.exitCode = failed ? 1 : 0;
