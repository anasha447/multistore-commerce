# Adventure Dose storefront

The shop at [adventuredose.in](https://adventuredose.in) and its staff console, built with Next.js 16, React 19, TypeScript, Tailwind CSS 4, GSAP and Three.js.

It shares the backend's code with Matessa, but uses its own backend copy and database. See the [main README](../README.md) for the whole system.

## How it talks to the backend

- **Public pages** are rendered on the server, which calls the backend directly.
- **The browser** calls only this site, under `/api/bff`. The server adds the access token from an HttpOnly cookie, so scripts never see it.
- **Every call** carries the store's name. It is fixed in the code (`lib/api/config.ts`), so two shops can't be mixed by a wrong setting.

## Folders

| Folder | What is inside |
|---|---|
| `app/` | Pages: shop, product, cart, checkout, orders, account and `/admin` |
| `app/api/` | Sign-in, sign-out and the proxy to the backend |
| `components/` | Interface parts, by area |
| `lib/` | Typed API client, session and security code. See [lib/README.md](lib/README.md) |
| `public/` | Pictures, logos and [size guides](public/size-guides/README.md) |

## Run it

To see the shop with its own backend and database, start the full local stack from the repository's root:

```bash
node scripts/local/stack.mjs up
```

Then open http://adventure.localhost:8088.

To work on pages alone, with a backend copy for this store on port 9080:

```bash
npm ci
npm run dev        # http://localhost:3000
```

| Setting | Meaning | Default |
|---|---|---|
| `API_GATEWAY_URL` | Backend address for sign-in and the proxy | the value below |
| `NEXT_PUBLIC_API_BASE_URL` | Backend address for public pages | `http://localhost:9080` |
| `SITE_URL` | Public address of the shop | taken from the request |
| `UPI_ID`, `UPI_PAYEE_NAME` | Where UPI payments go. Without `UPI_ID`, UPI is not offered | empty, `Adventure Dose` |
| `TRUST_PROXY_IP_HEADER` | `true` only behind this project's own Caddy | off |

## Checks

```bash
npm run lint
npm run build
```

The session and proxy tests run from the repository's root: `node --test scripts/ci/storefront-guards.test.mjs`.
