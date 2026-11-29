-- Contact form messages, and newsletter subscribers with the welcome code they were given.
create table contact_queries (
    id         bigint primary key check (id between 1000000000000000 and 9007199254740991),
    email      varchar(320)  not null,
    query_type varchar(120)  not null,
    message    varchar(4000) not null,
    status     varchar(20)   not null check (status in ('OPEN', 'RESOLVED')),
    created_at timestamptz   not null,
    updated_at timestamptz   not null
);
create index contact_queries_created_idx on contact_queries (created_at desc);

create table subscribers (
    id          bigint primary key check (id between 1000000000000000 and 9007199254740991),
    email       varchar(320) not null,
    coupon_code varchar(64),
    source      varchar(40),
    created_at  timestamptz  not null
);
create unique index subscribers_email_key on subscribers (lower(email));
create index subscribers_created_idx on subscribers (created_at desc);

grant select, insert, update, delete on contact_queries, subscribers to ${app_role};
