-- Orders handed to an outside maker (Qikink, ADR-0020): one row per order, claimed before the call so an event
-- delivered twice sends once. external_id is the maker's order id; external_status its last word on the order.
create table fulfilments (
    id              bigint generated always as identity primary key,
    order_id        bigint       not null unique references orders (id),
    provider        varchar(20)  not null check (provider in ('QIKINK')),
    reference       varchar(15)  not null unique,
    status          varchar(10)  not null check (status in ('SENDING', 'SENT', 'FAILED', 'HELD', 'DONE')),
    external_id     bigint unique,
    external_status varchar(60),
    attempts        integer      not null default 1,
    error           varchar(300),
    created_at      timestamptz  not null,
    updated_at      timestamptz  not null
);
create index fulfilments_sent on fulfilments (updated_at) where status = 'SENT';

grant select, insert, update, delete on fulfilments to ${app_role};
