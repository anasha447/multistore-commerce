# ADR-0024: Qikink SKUs are linked in the console, not in the environment

Status: accepted, 14 December 2026. Replaces point 2 of ADR-0020 (which variants Qikink makes).

## Context

ADR-0020 kept the link between our SKUs and Qikink's "My Products" SKUs in `QIKINK_SKUS`, read once at start. The
live Qikink account is in use now, and every new print-on-demand product meant editing `adventure.env` and restarting
the app. ADR-0020 named "editing the SKU map without a restart" as phase 2; the owner wants it now.

Qikink has no product API, so the store cannot look a Qikink SKU up or check it. Each size and colour is its own
Qikink SKU, so the link belongs to a variant (a product without variations sells its default variant).

## Decision

1. **The links live in Postgres.** Table `fulfilment_skus`: one row per linked variant, with the Qikink SKU and
   `plain` (a Qikink catalogue item sent unprinted, as `plain:` did in the env). A variant without a row is shipped
   by us. When an order reaches PAID, the links of its lines are read from the table, never from a cache, so a
   saved link counts for the next order. Orders already sent are not touched.
2. **Edited in the Adventure console, by ADMIN only.** A wrong SKU sends a real order to a real printer, so managers
   do not edit links. Four endpoints, a new `fulfilment` module of the contract (an addition: nothing existing
   changes):
   - `GET /api/fulfilment/products`: a page of products with how many of their active variants are linked;
     `complete=false` lists those that still need linking, `complete=true` those fully linked, and `search` matches
     the product name, our SKU or the Qikink SKU.
   - `GET /api/fulfilment/products/{productId}`: that product's active variants with both SKUs.
   - `PUT /api/variants/{id}/fulfilment`: links or relinks one variant.
   - `DELETE /api/variants/{id}/fulfilment`: unlinks it.
   Each change is audited. The console saves a product's changed rows one `PUT` or `DELETE` at a time.
3. **Only where Qikink is on.** The endpoints are always mapped, so the contract and the access matrix stay one list,
   but with `store.qikink.enabled` off (Matessa) every one answers `404`.
4. **The env list is read once more, then not needed.** On start, when the table is still empty, the pairs in
   `QIKINK_SKUS` whose SKU exists are copied in, and the start log says how many. After that the env is not read
   for links, so a link removed in the console stays removed. The owner deletes the line from `adventure.env`.

## Consequences

- No restart and no deploy for a new product: create it, link its variants on the console's Print on demand page.
- A typo in a Qikink SKU is found when Qikink refuses the order; the order is held for staff with Qikink's message,
  as before (ADR-0020, point 4).
- `fulfilment_skus` is owned by the fulfilment links service; the order sender only reads it.
- The rest of ADR-0020 stands: when orders go, how they are followed, mixed orders held, secrets in the environment.
