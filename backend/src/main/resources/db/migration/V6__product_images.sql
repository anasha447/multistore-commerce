-- Product images: an upload of this store or an https address. At most one primary image per product.
create table product_images (
    id            bigint primary key check (id between 1000000000000000 and 9007199254740991),
    product_id    bigint        not null references products,
    variant_id    bigint references product_variants,
    url           varchar(2048) not null,
    alt_text      varchar(255),
    display_order int           not null default 0,
    is_primary    boolean       not null,
    created_at    timestamptz   not null,
    updated_at    timestamptz   not null
);
create index product_images_product_idx on product_images (product_id, display_order, created_at);
create unique index product_images_one_primary on product_images (product_id) where is_primary;
create index product_images_url_idx on product_images (url);

grant select, insert, update, delete on product_images to ${app_role};
