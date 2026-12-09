# ADR-0022: A variant may have its own description

Status: accepted, 9 December 2026.

## Context

The owner wants a product's variations (Matessa's pack sizes, Adventure Dose's sizes and colours) to say different
things: what is in this pack, how many cups it makes, how this colour is finished. Until now only the product had a
description; a variant had a SKU, size, colour, price override, stock and restock level.

A storefront-only way was possible: one heading per size inside the product description, the page showing the section
of the chosen size. It was turned down: a typo in a heading shows the text for every size, all sizes share one 4000
character limit, and the console's variant form would not show a variant's own text.

Every product has a default variant, its own stock while it has no others (DATA-MODEL). It is never shown as a choice.

## Decision

1. **`product_variants.description`, `varchar(4000)`, nullable** (migration V20). `ProductVariantRequest` and
   `ProductVariantResponse` gain `description` (`@Size(max = 4000)`), written with the same marks as the product
   description (bold, italic, struck through, bullets), stored as plain text.
2. **The default variant never keeps one.** While a product has no variations, the product's description is its
   description; the service drops a description sent for the default variant, as it drops size and colour.
3. **The product page shows the chosen variant's description, or the product's** when the variant has none. So a
   product with variations can describe each one, and a variant left empty still shows the product's text.
4. **Like `size` and `color`, a `PUT` without `description` clears it.** Both consoles send it on every save.
5. **An addition:** no path, status or existing field changes. A storefront that does not know the field ignores it.

## Consequences

- The contract (CONTRACT-DTOS, API-CONTRACT), DATA-MODEL and BUSINESS-RULES list the field.
- The variant list is cached for 10 minutes; a cached list from before the change reads the field as null until it is
  cleared by the next catalog write or expires.
- Matessa's frozen storefront changes under ADR-0016's amendment process; Adventure Dose's console sends the field too,
  so saving a variant there never clears it.
