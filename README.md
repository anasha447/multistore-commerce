# Multistore commerce

Backend of a small e-commerce platform and the Matessa storefront it serves.

| Folder | What |
|---|---|
| `backend/` | Spring Boot application in layers (controller, service, repository), Java 21. One running copy and one database per store |
| `frontend/` | Matessa storefront, Next.js. Frozen: the backend fits it, not the other way round |
| `docs/` | Architecture, API contract, business rules, decisions |
| `CONTEXT.md` | The words used in code and documents |

Postgres 17 holds the truth, Redis answers repeated reads and rate limits, images live in Cloudflare R2.

## Run it locally

Needs JDK 21, Node 22 or newer and Docker.

```bash
node scripts/local/setup-local.mjs                     # once: writes local settings with random passwords
cd backend
docker compose up -d --wait                      # Postgres on 5434, Redis on 6381, this machine only
./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # the app on port 9080
cd ../frontend && npm ci && npm run dev          # the storefront on port 3100
```

`./mvnw verify` in `backend/` runs every test; it starts its own containers. With app and storefront running,
`node scripts/smoke/sign-in.mjs` checks sign-in through the storefront; `catalog.mjs` creates, edits, uploads and
deactivates through the admin's paths and checks the shop shows it; `cart.mjs` runs a customer cart, a guest
basket, the coupon preview and the admin coupon and discount calls; `checkout.mjs` places guest and signed-in
orders (double click, retry, tracking, cancel) and walks the admin order steps; `engagement.mjs` reviews a product, keeps it
in a wishlist, sends the contact form, signs up for the newsletter and opens every dashboard; `limits.mjs` checks limits by visitor address
(storefront started with `TRUST_PROXY_IP_HEADER=true`). The first admin is in `backend/.env`. Uploaded images go to
`deploy/local/media/` locally (`MEDIA_STORE=local`).

## The server's stack on this computer

`deploy/` holds what the server runs: Compose, Caddy, the Postgres and Redis setup, backups and `deploy.sh`.
`node scripts/local/stack.mjs up` builds the images and starts that stack here, both stores, with Caddy on
`127.0.0.1:8088`, an S3 server in place of R2 and Mailpit in place of the mail server (inbox on `127.0.0.1:8025`).
Its settings and passwords are generated into `deploy/local/`. `node scripts/smoke/production.mjs` then runs the
60 storefront checks through Caddy, and `node scripts/local/restore-check.mjs` restores the newest backups into an empty
Postgres and compares them with the live data. `node scripts/load/load.mjs browse` and `checkout` run the load tests (TESTING 5) with k6 on the store's network.
`node scripts/local/stack.mjs down` stops it.

## Releases

A merge on `main` whose CI passes builds the backend image and pushes it to GitHub's registry
(`.github/workflows/release.yml`). It is deployed by digest only, after the owner approves it in the GitHub
environment `production`: `deploy/deploy.sh <image>@sha256:…` backs up, then moves one store at a time, waits up
to 90 s for it to be ready, checks a page and the API through Caddy, and puts a failing store back on its previous
image. The deploy job is skipped until the server exists (`DEPLOY_HOST`).

## Work

Work is tracked in [milestones](https://github.com/anasha447/multistore-commerce/milestones), one per sprint.
The documents on security, Cloudflare and deployment are kept off this repository; links to them do not resolve here.
