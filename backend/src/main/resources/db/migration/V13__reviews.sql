-- One review per account per product.
create table reviews (
    id          bigint primary key check (id between 1000000000000000 and 9007199254740991),
    product_id  bigint      not null references products,
    user_id     bigint      not null references users,
    rating      int         not null check (rating between 1 and 5),
    review_text varchar(4000),
    created_at  timestamptz not null,
    updated_at  timestamptz not null
);
create unique index reviews_one_per_account on reviews (product_id, user_id);
create index reviews_product_idx on reviews (product_id, created_at desc);

grant select, insert, update, delete on reviews to ${app_role};
