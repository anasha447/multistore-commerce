-- One row per checkout key, written in the order's own transaction: a key either points at a committed order or
-- does not exist, so there is no "in progress" state to clean up. A second request with the same key waits on the
-- first one's row lock. Rows are removed after 24 hours.
create table idempotency_requests (
    idem_key     varchar(80)  primary key,
    requester    varchar(330) not null,
    request_hash varchar(64)  not null,
    order_id     bigint references orders,
    created_at   timestamptz  not null
);
create index idempotency_requests_created_idx on idempotency_requests (created_at);

grant select, insert, update, delete on idempotency_requests to ${app_role};
