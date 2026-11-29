-- Coupon codes. Uses are claimed and given back with guarded statements inside the order transaction, so the
-- count never passes max_uses, and staff edits never write used_count.
create table coupons (
    id             bigint primary key check (id between 1000000000000000 and 9007199254740991),
    code           varchar(64)    not null,
    discount_type  varchar(20)    not null check (discount_type in ('PERCENTAGE', 'FIXED_AMOUNT')),
    discount_value numeric(12, 2) not null check (discount_value >= 0),
    min_spend      numeric(12, 2) check (min_spend >= 0),
    max_uses       int check (max_uses >= 1),
    used_count     int            not null default 0 check (used_count >= 0),
    per_user_limit int check (per_user_limit >= 1),
    valid_from     timestamptz    not null,
    valid_until    timestamptz    not null,
    active         boolean        not null,
    created_at     timestamptz    not null,
    updated_at     timestamptz    not null,
    constraint coupons_dates check (valid_until > valid_from)
);
create unique index coupons_code_key on coupons (code);
create index coupons_created_idx on coupons (created_at);

-- One per order. Customer key: u:<user id>, or e:<lower-cased email> for guests.
create table coupon_redemptions (
    id           bigint primary key check (id between 1000000000000000 and 9007199254740991),
    coupon_id    bigint       not null references coupons,
    customer_key varchar(320) not null,
    order_number varchar(40)  not null,
    returned_at  timestamptz,
    created_at   timestamptz  not null default now()
);
create unique index coupon_redemptions_order_key on coupon_redemptions (order_number);
create index coupon_redemptions_open_idx on coupon_redemptions (coupon_id, customer_key) where returned_at is null;

grant select, insert, update, delete on coupons, coupon_redemptions to ${app_role};
