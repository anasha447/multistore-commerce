# ADR-0016: The Matessa storefront lives in this repository

Status: accepted, 24 November 2026

## Context

The documents assumed a backend-only repository. The owner wants the backend checked against the real storefront on every push.

## Decision

`frontend/` holds the Matessa storefront, imported once and tagged `storefront-baseline`. It stays frozen for v1: CI fails a change under `frontend/` that is not a declared storefront change. Adventure stays outside and launches later.

## Consequences

One clone runs the whole shop. Storefront lint findings stay open until the freeze ends, so lint reports and does not block.

## Amendment, 29 November 2026

Security updates of the storefront's build tools change only `frontend/package-lock.json`. The owner allowed them,
so the frozen check leaves that one file out. No source file, setting or `package.json` may change; the storefront
job installs from the new lock file, builds, type-checks and audits it, so a broken update still fails CI.

## Second amendment, 29 November 2026

After a guest order was placed, the checkout page emptied the basket and its own empty-cart guard sent the browser
to `/cart`, overriding the confirmation page (found in Sprint 7). The owner allowed one fix: a flag set when the
order is placed keeps the guard from firing. Only `frontend/components/checkout/CheckoutView.tsx` changed: one flag, set in one place and read in one (six lines with its comment).
The frozen check leaves that file out of the comparison and instead pins it by SHA-256 to the approved
version, so any other change to it still fails CI.
