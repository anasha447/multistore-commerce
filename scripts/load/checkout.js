// 10 guest checkouts a second for a minute through Caddy and the storefront (TESTING 5), all for one variant
// with less stock than orders: exactly the stock is sold, the rest is refused, and nothing is oversold.
// Run by scripts/load/load.mjs inside the store's network.
import http from "k6/http";
import { check } from "k6";
import { Counter } from "k6/metrics";

const CADDY = "http://caddy";
const APP = __ENV.APP;
const STOCK = Number(__ENV.STOCK ?? 500);
const RATE = Number(__ENV.RATE ?? 10);
const placed = new Counter("orders_placed");
const refused = new Counter("orders_refused_out_of_stock");

export const options = {
  scenarios: {
    checkout: { executor: "constant-arrival-rate", rate: RATE, timeUnit: "1s", duration: __ENV.DURATION ?? "1m", preAllocatedVUs: 30, maxVUs: 60 },
  },
  thresholds: {
    "http_req_duration{name:checkout}": ["p(95)<800"],
    [`orders_placed`]: [`count==${STOCK}`],
    "checks": ["rate==1"],
  },
  summaryTrendStats: ["avg", "p(50)", "p(95)", "p(99)", "max"],
};

const app = (method, path, body, token) => http.request(method, `${APP}${path}`, body ? JSON.stringify(body) : null, {
  headers: { "X-Tenant-ID": __ENV.STORE, "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
});

export function setup() {
  const token = app("POST", "/api/auth/login", { email: __ENV.ADMIN_EMAIL, password: __ENV.ADMIN_PASSWORD }).json("accessToken");
  if (!token) throw new Error("admin sign-in failed: run the storefront checks once, they change the seeded password");
  const tag = Date.now().toString(36);
  const category = app("POST", "/api/categories", { name: `Load ${tag}`, slug: `load-${tag}`, displayOrder: 0 }, token).json("id");
  const product = app("POST", "/api/products", { categoryId: category, name: `Load ${tag}`, slug: `load-${tag}`, basePrice: 250, stockQuantity: STOCK }, token).json("id");
  const variant = app("GET", `/api/products/${product}/variants`, null, token).json("0.id");
  return { token, category, product, variant };
}

export default function (data) {
  const body = {
    guestEmail: `load-${__VU}-${__ITER}@example.com`,
    items: [{ productVariantId: data.variant, quantity: 1 }],
    shippingAddress: { recipientName: "Load Test", line1: "12 MG Road", city: "Bengaluru", state: "Karnataka", postalCode: "560001", country: "India", phone: "9876543210" },
    paymentMethod: "COD",
    shippingMethod: "Standard",
  };
  const r = http.post(`${CADDY}/api/bff/api/orders/guest`, JSON.stringify(body), {
    headers: {
      Host: __ENV.HOST, "Cf-Connecting-Ip": `198.18.${__VU}.${(__ITER % 250) + 1}`, "sec-fetch-site": "same-origin",
      "Content-Type": "application/json", "Idempotency-Key": `${__VU}-${__ITER}-${Date.now()}`,
    },
    tags: { name: "checkout" },
    responseCallback: http.expectedStatuses(201, 409),
  });
  if (r.status === 201) placed.add(1);
  if (r.status === 409) refused.add(1);
  check(r, { "placed, or refused as out of stock": (x) => x.status === 201 || (x.status === 409 && /stock/i.test(x.body)) });
}

export function teardown(data) {
  const stock = app("GET", `/api/variants/${data.variant}`, null, data.token).json("stockQuantity");
  check(stock, { "stock ends at 0, never below": (s) => s === 0 });
  console.log(`stock left: ${stock}`);
  app("DELETE", `/api/products/${data.product}`, null, data.token);
  app("DELETE", `/api/categories/${data.category}`, null, data.token);
}
