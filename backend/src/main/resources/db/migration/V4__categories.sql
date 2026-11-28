-- Categories: a tree of any depth. Never deleted, only made inactive.
create table categories (
    id            bigint primary key check (id between 1000000000000000 and 9007199254740991),
    parent_id     bigint references categories,
    name          varchar(255)  not null,
    slug          varchar(255)  not null,
    description   varchar(1000),
    image_url     varchar(1000),
    display_order int           not null default 0,
    active        boolean       not null,
    created_at    timestamptz   not null,
    updated_at    timestamptz   not null,
    check (parent_id is null or parent_id <> id)
);
create unique index categories_slug_key on categories (slug);
create index categories_listed_idx on categories (parent_id, display_order, name) where active;

grant select, insert, update, delete on categories to ${app_role};
