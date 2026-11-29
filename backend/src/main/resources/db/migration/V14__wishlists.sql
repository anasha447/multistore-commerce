-- One wishlist per account, created on first use; a variant appears once in it.
create table wishlists (
    id         bigint primary key check (id between 1000000000000000 and 9007199254740991),
    user_id    bigint      not null references users,
    created_at timestamptz not null
);
create unique index wishlists_user_key on wishlists (user_id);

create table wishlist_items (
    id          bigint primary key check (id between 1000000000000000 and 9007199254740991),
    wishlist_id bigint      not null references wishlists on delete cascade,
    variant_id  bigint      not null references product_variants,
    added_at    timestamptz not null
);
create unique index wishlist_items_variant_key on wishlist_items (wishlist_id, variant_id);
create index wishlist_items_variant_idx on wishlist_items (variant_id);

grant select, insert, update, delete on wishlists, wishlist_items to ${app_role};
