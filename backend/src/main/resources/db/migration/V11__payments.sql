-- Every attempt to be paid for an order, whoever the provider. Cash on delivery is an attempt too.
create table payment_attempts (
    id           bigint primary key check (id between 1000000000000000 and 9007199254740991),
    order_id     bigint         not null references orders,
    provider     varchar(30)    not null,
    provider_ref varchar(100)   not null,
    amount       numeric(12, 2) not null check (amount >= 0),
    currency     varchar(3)     not null,
    status       varchar(20)    not null check (status in ('PENDING', 'COMPLETED', 'FAILED', 'REFUNDED')),
    created_at   timestamptz    not null,
    updated_at   timestamptz    not null
);
create unique index payment_attempts_provider_key on payment_attempts (provider, provider_ref);
create index payment_attempts_order_idx on payment_attempts (order_id);

grant select, insert, update, delete on payment_attempts to ${app_role};
