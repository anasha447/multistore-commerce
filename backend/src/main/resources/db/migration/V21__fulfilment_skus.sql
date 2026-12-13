-- Which variants an outside maker makes, and under which of its SKUs (ADR-0024). Edited in the adventure console; read
-- when an order is sent, never cached. A variant without a row is shipped by the store itself. plain: a maker's
-- catalogue item sent unprinted (Qikink's sandbox has no "My Products").
create table fulfilment_skus (
    variant_id   bigint      primary key references product_variants (id),
    provider     varchar(20) not null check (provider in ('QIKINK')),
    external_sku varchar(60) not null,
    plain        boolean     not null default false,
    created_at   timestamptz not null,
    updated_at   timestamptz not null
);

grant select, insert, update, delete on fulfilment_skus to ${app_role};
