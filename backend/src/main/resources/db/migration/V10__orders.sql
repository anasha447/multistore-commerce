-- Orders, their lines and their history. Lines keep the name, SKU and price of the moment of sale. The history is
-- append-only: the app role can add to it, never change it.
create table orders (
    id                        bigint primary key check (id between 1000000000000000 and 9007199254740991),
    order_number              varchar(40)    not null,
    user_id                   bigint references users,
    guest_email               varchar(255),
    status                    varchar(20)    not null check (status in ('PENDING', 'PAID', 'SHIPPED', 'DELIVERED', 'CANCELLED')),
    subtotal                  numeric(12, 2) not null check (subtotal >= 0),
    discount_amount           numeric(12, 2) not null check (discount_amount >= 0),
    total                     numeric(12, 2) not null check (total >= 0),
    coupon_code               varchar(64),
    shipping_address_snapshot jsonb          not null,
    shipping_state            varchar(80),
    payment_status            varchar(20)    not null check (payment_status in ('PENDING', 'COMPLETED', 'FAILED', 'REFUNDED')),
    payment_method            varchar(20)    not null check (payment_method in ('CARD', 'PAYPAL', 'COD', 'ONLINE')),
    transaction_id            varchar(100),
    shipping_status           varchar(20)    not null check (shipping_status in ('PENDING', 'SHIPPED', 'DELIVERED', 'RETURNED')),
    shipping_method           varchar(100),
    tracking_number           varchar(100),
    hold_expires_at           timestamptz,
    version                   bigint         not null default 0,
    created_at                timestamptz    not null,
    updated_at                timestamptz    not null,
    constraint orders_one_buyer check ((user_id is null) <> (guest_email is null)),
    constraint orders_total check (total = subtotal - discount_amount)
);
create unique index orders_number_key on orders (order_number);
create index orders_user_idx on orders (user_id, created_at desc);
create index orders_status_idx on orders (status, created_at desc);
create index orders_created_idx on orders (created_at desc);
create index orders_state_idx on orders (shipping_state);

create table order_items (
    id                    bigint primary key check (id between 1000000000000000 and 9007199254740991),
    order_id              bigint         not null references orders,
    line_no               int            not null check (line_no >= 1),
    variant_id            bigint         not null references product_variants,
    product_name_snapshot varchar(255)   not null,
    sku_snapshot          varchar(100)   not null,
    unit_price_snapshot   numeric(12, 2) not null check (unit_price_snapshot >= 0),
    quantity              int            not null check (quantity between 1 and 20)
);
create unique index order_items_line_key on order_items (order_id, line_no);

create table order_status_history (
    id          bigint primary key check (id between 1000000000000000 and 9007199254740991),
    order_id    bigint      not null references orders,
    from_status varchar(20),
    to_status   varchar(20) not null,
    note        varchar(500),
    changed_by  bigint references users,
    changed_at  timestamptz not null
);
create index order_status_history_order_idx on order_status_history (order_id, changed_at);

grant select, insert, update, delete on orders, order_items to ${app_role};
grant select, insert on order_status_history to ${app_role};
