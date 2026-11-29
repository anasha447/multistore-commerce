-- One cart per account, its lines in the order added. A variant appears once per cart, 1 to 20 units.
create table carts (
    id         bigint primary key check (id between 1000000000000000 and 9007199254740991),
    user_id    bigint      not null references users,
    created_at timestamptz not null,
    updated_at timestamptz not null
);
create unique index carts_user_key on carts (user_id);
create index carts_updated_idx on carts (updated_at);

create table cart_items (
    id         bigint primary key check (id between 1000000000000000 and 9007199254740991),
    cart_id    bigint      not null references carts on delete cascade,
    variant_id bigint      not null references product_variants,
    quantity   int         not null check (quantity between 1 and 20),
    added_at   timestamptz not null
);
create unique index cart_items_variant_key on cart_items (cart_id, variant_id);

grant select, insert, update, delete on carts, cart_items to ${app_role};
