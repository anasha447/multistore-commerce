-- Products, their variants, and stock. Stock lives apart from the variant, so catalog edits and sales
-- never fight for one row. Every stock change is a movement; the app role may only add movements.
create table products (
    id          bigint primary key check (id between 1000000000000000 and 9007199254740991),
    category_id bigint         not null references categories,
    name        varchar(255)   not null,
    slug        varchar(255)   not null,
    description varchar(4000),
    base_price  numeric(12, 2) not null check (base_price >= 0),
    brand       varchar(255),
    active      boolean        not null,
    created_at  timestamptz    not null,
    updated_at  timestamptz    not null
);
create unique index products_slug_key on products (slug);
create index products_category_idx on products (category_id, active, created_at desc);
create index products_listed_idx on products (active, created_at desc);

create table product_variants (
    id             bigint primary key check (id between 1000000000000000 and 9007199254740991),
    product_id     bigint         not null references products,
    sku            varchar(100)   not null,
    size           varchar(50),
    color          varchar(50),
    price_override numeric(12, 2) check (price_override >= 0),
    restock_level  int check (restock_level >= 0),
    active         boolean        not null,
    is_default     boolean        not null,
    version        bigint         not null default 0,
    created_at     timestamptz    not null,
    updated_at     timestamptz    not null
);
create unique index product_variants_sku_key on product_variants (sku);
create unique index product_variants_one_default on product_variants (product_id) where is_default;
create index product_variants_product_idx on product_variants (product_id, created_at);

create table stock_levels (
    variant_id bigint primary key references product_variants,
    quantity   int         not null check (quantity >= 0),
    version    bigint      not null default 0,
    updated_at timestamptz not null default now()
);

create table stock_movements (
    id             bigint generated always as identity primary key,
    variant_id     bigint      not null references product_variants,
    delta          int         not null check (delta <> 0),
    quantity_after int         not null check (quantity_after >= 0),
    reason         varchar(20) not null check (reason in ('ADJUSTMENT', 'SALE', 'RETURN')),
    reference      varchar(80),
    actor_id       bigint,
    created_at     timestamptz not null default now()
);
create unique index stock_movements_once on stock_movements (reference, variant_id, reason) where reference is not null;
create index stock_movements_variant_idx on stock_movements (variant_id, created_at);

grant select, insert, update, delete on products, product_variants, stock_levels to ${app_role};
grant select, insert on stock_movements to ${app_role};
