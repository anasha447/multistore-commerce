# Multistore Commerce

[![ci](https://github.com/anasha447/multistore-commerce/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/anasha447/multistore-commerce/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)
![Next.js 16](https://img.shields.io/badge/Next.js-16-black)
![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-336791)

One Spring Boot backend that runs two separate online shops in production, each with its own storefront, database and domain.

| Shop | Sells | Live |
|---|---|---|
| **Matessa** | Yerba mate | [matessa.in](https://matessa.in) |
| **Adventure Dose** | Adventure clothing, partly printed on demand | [adventuredose.in](https://adventuredose.in) |

## Highlights

- **One codebase, two isolated shops.** The same backend image runs once per shop, with separate databases, users and signing keys.
- **Several cache layers.** Cloudflare, Redis and Postgres each have a clear job. Checkout never trusts a cached price or stock.
- **No open ports.** The server is reached only through a Cloudflare Tunnel, including SSH.
- **Safe releases.** Images are scanned, deployed by digest after an approval, and rolled back if a shop fails its health check.
- **Tested backups.** Every backup is encrypted before it leaves the server, and a nightly test restores a backup and compares the data.

## Architecture

```mermaid
flowchart LR
  V[Visitor] --> CF[Cloudflare<br/>DNS, HTTPS, cache]
  CF -->|Tunnel| C[Caddy]
  subgraph VM[Azure VM, Docker Compose]
    C --> MW[Matessa storefront<br/>Next.js]
    C --> AW[Adventure Dose storefront<br/>Next.js]
    MW --> MA[Backend copy<br/>matessa]
    AW --> AA[Backend copy<br/>adventure]
    MA --> P[(Postgres<br/>one database per shop)]
    AA --> P
    MA --> R[(Redis)]
    AA --> R
  end
  MA --> S[(Cloudflare R2<br/>images)]
  AA --> S
```

The browser talks only to its own storefront, which keeps the session in HttpOnly cookies and calls the backend.
The backend is a layered monolith: controllers, services and repositories, split by feature. Architecture tests check these rules on every build.

## Tech stack

| Area | Used |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security, Spring Data JPA, Flyway, Spring Modulith events |
| Data | PostgreSQL 17, Redis 7, Cloudflare R2 |
| Storefronts | Next.js 16, React 19, TypeScript, Tailwind CSS 4, Three.js |
| Tests | JUnit, Testcontainers, ArchUnit, Node test runner, k6 |
| Operations | Docker Compose, Caddy, Cloudflare, GitHub Actions, Trivy, Azure |

## Features

- **Shopping:** catalog with variants and categories, guest and signed-in cart, coupons and discounts, checkout, order tracking, wishlist, reviews
- **Role-based access:** three roles, each with its own permissions (see below)
- **Accounts:** RS256 access tokens, rotating refresh tokens, rate limits and an audit log
- **Adventure Dose only:** UPI payments confirmed by staff, and print-on-demand orders through Qikink

### Roles and permissions

| Role | Permissions |
|---|---|
| **Customer** | Own cart, orders, addresses, wishlist and reviews |
| **Manager** | Products, categories, images, stock, prices, coupons, order status and shipping, customer messages, sales dashboards |
| **Admin** | Everything a manager can do, plus user and staff accounts, customer analytics and print-on-demand settings |

Guests can browse, check out and track an order without an account. The API denies access by default: every endpoint is
listed with the roles that may call it, a test compares that list with the API contract, and customers can only reach their own data.

The API has 96 documented endpoints. See the [API contract](docs/API-CONTRACT.md).

## Decisions worth reading

| Decision | Why |
|---|---|
| [One copy and one database per shop](docs/adr/0002-app-per-store.md) | A mistake in one shop can't show another shop's data |
| [Monolith instead of microservices](docs/adr/0001-modular-monolith.md) | The current business logic does not need distributed services. Clear feature boundaries keep the system simple to run and leave room to extract services as it grows |
| [Stored events instead of Kafka](docs/adr/0005-no-broker.md) | Emails survive a restart without another service to run |
| [Stock inside the order transaction](docs/adr/0006-stock-in-the-order-transaction.md) | Keeps stock, coupons and orders consistent under concurrent checkouts |
| [Cloudflare Tunnel](docs/adr/0009-tunnel-and-access.md) | The server needs no open web ports |

All decisions are in [docs/adr](docs/adr).

## Run it locally

You need JDK 21, Node 22 or newer, and Docker.

```bash
node scripts/local/setup-local.mjs      # once: writes local settings with random passwords

cd backend
docker compose up -d --wait             # Postgres on 5434, Redis on 6381
./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # backend on port 9080
```

In a second terminal:

```bash
cd frontend
npm ci
npm run dev                             # Matessa on http://localhost:3100
```

The first admin account is written to `backend/.env`.

**Both shops, as in production:** `node scripts/local/stack.mjs up` builds the images and starts the whole stack with both shops at http://matessa.localhost:8088 and http://adventure.localhost:8088. Local services replace R2 and the mail server. Stop it with `node scripts/local/stack.mjs down`.

## Tests

| Command | What it checks |
|---|---|
| `./mvnw verify` in `backend/` | Unit, integration and architecture tests, with real Postgres and Redis containers |
| `node scripts/smoke/production.mjs` | Both storefronts on the local production stack |
| `node scripts/local/restore-check.mjs` | The newest backups can be restored and match the live data |
| `node scripts/load/load.mjs checkout` | Checkout performance and stock consistency under load |

The goals and measured results are in [docs/TESTING.md](docs/TESTING.md).

## Releases

```mermaid
flowchart LR
  A[Push] --> B[CI: tests, builds, scans]
  B --> C[Merge to main]
  C --> D[Build and scan<br/>changed images]
  D --> E{Owner approves}
  E --> F[Back up, then update<br/>one shop at a time]
  F --> G{Healthy?}
  G -->|Yes| H[Clear edge cache,<br/>check from outside]
  G -->|No| I[Previous image back]
```

The workflows are in [.github/workflows](.github/workflows), and the server files are in [deploy](deploy).

## Project structure

| Folder | What is inside |
|---|---|
| `backend/` | Spring Boot application |
| `frontend/` | Matessa storefront |
| `second-frontend/` | Adventure Dose storefront |
| `deploy/` | Compose, Caddy, backups and the deploy script |
| `scripts/` | Local setup, CI, smoke and load tests |
| `docs/` | Architecture, API contract, business rules and decisions |

## Author

Built and run by [Anas Habib](https://github.com/anasha447).
