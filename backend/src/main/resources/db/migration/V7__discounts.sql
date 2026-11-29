-- Discounts lower the price of one product, or of a category and everything below it, between two moments.
create table discounts (
    id          bigint primary key check (id between 1000000000000000 and 9007199254740991),
    product_id  bigint references products,
    category_id bigint references categories,
    type        varchar(20)    not null check (type in ('PERCENTAGE', 'FIXED_AMOUNT')),
    value       numeric(12, 2) not null check (value >= 0),
    valid_from  timestamptz    not null,
    valid_to    timestamptz    not null,
    active      boolean        not null,
    created_by  bigint references users,
    created_at  timestamptz    not null,
    updated_at  timestamptz    not null,
    constraint discounts_one_target check ((product_id is null) <> (category_id is null)),
    constraint discounts_dates check (valid_to > valid_from),
    constraint discounts_percentage check (type <> 'PERCENTAGE' or value <= 100)
);
create index discounts_product_idx on discounts (product_id) where product_id is not null;
create index discounts_category_idx on discounts (category_id) where category_id is not null;

grant select, insert, update, delete on discounts to ${app_role};
