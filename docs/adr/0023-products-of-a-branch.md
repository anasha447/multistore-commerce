# ADR-0023: The product list may include a category's subcategories

Status: accepted, 10 December 2026.

## Context

A product may sit in any category, a subcategory too: the backend checks only that the category exists. The Adventure
shop shows one tab per top-level category, and `GET /api/products?categoryId=` filters exactly one category. So a
product put in "Apparel › Jackets" showed under All but not under Apparel. The owner wants it under Apparel.

The storefront could ask for each subcategory and merge the pages itself. It was turned down: sorting and page
numbers across several lists do not add up, and the tab's count would need one call per subcategory.

## Decision

1. **`GET /api/products` takes `includeSubcategories`** (default `false`). With a `categoryId`, it lists products of that
   category and of every **active** category below it, at any depth, as one sorted page. Without a `categoryId` the
   flag changes nothing.
2. **Inactive subcategories are left out**, as the category tree leaves them out; a product in one is still found by
   id and slug. With `includeInactive=true` from staff, inactive products of the branch are listed too.
3. **Cached like the exact list**, the flag part of the key. Every category or product write clears the product pages,
   so moving a category to another parent is seen at once.
4. **An addition:** no path, status or field changes. Without the flag every answer is as before.

## Consequences

- Both shops pass the flag for their tabs and counts, Matessa also for Our Blends (ADR-0016, twenty-third amendment).
- A deep tree costs one recursive query per uncached page, as the category path already does.
