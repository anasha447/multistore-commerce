// 50 shoppers browsing through Caddy and the storefront, as visitors arrive (TESTING 5), then a burst of
// cached reads at the app itself. Run by scripts/load/load.mjs inside the store's network.
import http from "k6/http";
import { check, sleep } from "k6";
import { Rate } from "k6/metrics";

const CADDY = "http://caddy";
const APP = __ENV.APP; // e.g. http://matessa-app:8080
const HOST = __ENV.HOST; // the store's domain, as Caddy routes it
const SHOPPERS = Number(__ENV.SHOPPERS ?? 50);
const DURATION = __ENV.DURATION ?? "10m";
const hitRate = new Rate("catalog_cache_hits");

export const options = {
  scenarios: {
    // shoppers arrive over a minute and then stay: all at once would move in waves no real crowd makes
    shoppers: { executor: "ramping-vus", startVUs: 0, stages: [{ duration: "1m", target: SHOPPERS }, { duration: DURATION, target: SHOPPERS }],
      gracefulRampDown: "30s", gracefulStop: "30s", exec: "shop" },
    // below what one address may send (40 a second, then 429), and after the shoppers have left
    app: { executor: "constant-arrival-rate", rate: 30, timeUnit: "1s", duration: "1m", preAllocatedVUs: 10,
      startTime: `${parseInt(DURATION, 10) * (DURATION.endsWith("m") ? 60 : 1) + 95}s`, exec: "cachedAtTheApp" },
  },
  thresholds: {
    "http_req_failed": ["rate==0"],
    "checks": ["rate==1"],
    "http_req_duration{scenario:app}": ["p(95)<20"],
    "catalog_cache_hits": ["rate>=0.95"],
  },
  summaryTrendStats: ["avg", "p(50)", "p(95)", "p(99)", "max"],
};

const CATALOG = ["product", "product-pages", "category-lists", "category", "variants", "images", "review-summary"];
function cacheCounts() {
  const count = (result) => CATALOG.reduce((sum, cache) => {
    const r = http.get(`${APP.replace(":8080", ":8081")}/actuator/metrics/cache.gets?tag=cache:${cache}&tag=result:${result}`,
      { tags: { name: "metrics" }, responseCallback: http.expectedStatuses(200, 404) });
    return sum + (r.status === 200 ? r.json("measurements.0.value") : 0);
  }, 0);
  return { hit: count("hit"), miss: count("miss") };
}

const app = (method, path, body, token) => http.request(method, `${APP}${path}`, body ? JSON.stringify(body) : null, {
  headers: { "X-Tenant-ID": __ENV.STORE, "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
  tags: { name: "setup" },
});

// a catalog of 20 products in two categories, made for the run and deactivated after it
export function setup() {
  const token = app("POST", "/api/auth/login", { email: __ENV.ADMIN_EMAIL, password: __ENV.ADMIN_PASSWORD }).json("accessToken");
  if (!token) throw new Error("admin sign-in failed: run the storefront checks once, they change the seeded password");
  const tag = Date.now().toString(36);
  const categories = [0, 1].map((n) => app("POST", "/api/categories", { name: `Browse ${tag} ${n}`, slug: `browse-${tag}-${n}`, displayOrder: n }, token).json("id"));
  const made = Array.from({ length: 20 }, (_, n) => app("POST", "/api/products", {
    categoryId: categories[n % 2], name: `Browse ${tag} ${n}`, slug: `browse-${tag}-${n}`, description: "Load test", basePrice: 200 + n * 10, stockQuantity: 50,
  }, token).json());
  return { token, categories, slugs: made.map((p) => p.slug), ids: made.map((p) => p.id), before: cacheCounts() };
}

// one visitor address per shopper, written by Caddy into the header the storefront trusts
const visitor = () => `203.0.${(__VU >> 8) & 255}.${__VU & 255}`;
const page = (path, name) => {
  const r = http.get(`${CADDY}${path}`, { headers: { Host: HOST, "Cf-Connecting-Ip": visitor(), "sec-fetch-site": "same-origin" }, tags: { name } });
  if (r.status !== 200) console.warn(`${name}: ${r.status} ${String(r.body).slice(0, 160)}`);
  return r;
};

export function shop(data) {
  if (__ITER === 0) sleep(Math.random() * 5);
  const i = Math.floor(Math.random() * data.slugs.length);
  check(page("/", "home"), { "home 200": (r) => r.status === 200 });
  sleep(1 + Math.random() * 2);
  check(page("/shop", "shop"), { "shop 200": (r) => r.status === 200 });
  check(page("/api/bff/api/products?size=12", "bff products"), { "list 200": (r) => r.status === 200 });
  sleep(1 + Math.random() * 2);
  check(page(`/product/${data.slugs[i]}`, "product page"), { "product 200": (r) => r.status === 200 });
  check(page(`/api/bff/api/products/${data.ids[i]}/variants`, "bff variants"), { "variants 200": (r) => r.status === 200 });
  sleep(2 + Math.random() * 3);
}

export function cachedAtTheApp(data) {
  const r = http.get(`${APP}/api/products/${data.ids[__ITER % data.ids.length]}`, { headers: { "X-Tenant-ID": __ENV.STORE }, tags: { name: "app product" } });
  check(r, { "app product 200": (x) => x.status === 200 });
}

export function teardown(data) {
  const after = cacheCounts();
  const hits = after.hit - data.before.hit, misses = after.miss - data.before.miss;
  for (let n = 0; n < hits; n++) hitRate.add(true);
  for (let n = 0; n < misses; n++) hitRate.add(false);
  console.log(`catalog cache: ${hits} hits, ${misses} misses`);
  for (const id of data.ids) app("DELETE", `/api/products/${id}`, null, data.token);
  for (const id of data.categories) app("DELETE", `/api/categories/${id}`, null, data.token);
}
