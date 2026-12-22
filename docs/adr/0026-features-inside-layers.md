# ADR-0026: Features inside the layers

Status: accepted, 22 December 2026. Refines ADR-0018 and ADR-0019; the layers and their direction stay.

## Context

The layer packages had grown to as many as 41 classes each. A class was found by searching, not by looking, and nothing
showed which classes belong together. The owner asked for smaller packages.

## Decision

1. **Each layer is split by feature**, with the same names everywhere: `account`, `catalog`, `promotion`, `cart`, `order`,
   `fulfilment`, `engagement`, `analytics`, `notification`, `audit`. So `order` is found in `controller.order`,
   `dto.request.order`, `dto.response.order`, `service.interfaces.order`, `service.impl.order`, `repository.order` and
   `model.order`.
2. **`security` and `config` are split by technical job**: `security.token`, `password`, `ratelimit`, `request`;
   `config.cache`, `mail`, `media`, `payment`, `fulfilment`. What ties them together stays at the top.
3. **What every feature uses stays directly in its layer**: `BaseEntity`, `ErrorResponse`, the enums in `model.enums`.
4. Events are in `service.event`, values and helpers that several services share in `service.support`.
5. Tests are in the package of what they test.
6. `scripts/` is split by who runs them: `ci` (CI and releases), `local` (this computer's stack), `load`, `smoke`.

Not chosen: a folder per feature holding its own controller, service and entities. That is ADR-0001's structure, which
ADR-0018 replaced at the owner's wish.

## Consequences

- A feature has the same address in every layer. A new class has one obvious place, and a layer test fails the build when it
  is put elsewhere.
- Java gives sub-packages no special access, so a helper used by two features is public. Service implementations still are not.
- Stored events carry class names. Moving a listener or an event needs a migration that renames what is still waiting.
