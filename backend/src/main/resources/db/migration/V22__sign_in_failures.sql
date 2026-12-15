-- Wrong passwords count for one account and one network together, so a stranger cannot lock the owner out.
-- The network is hashed. users.failed_logins and users.locked_until are not used any more: drop them one release later.
create table sign_in_failures (
    user_id      bigint      not null references users,
    network      varchar(64) not null,
    failures     int         not null check (failures >= 0),
    locked_until timestamptz,
    updated_at   timestamptz not null,
    primary key (user_id, network)
);
create index sign_in_failures_updated_idx on sign_in_failures (updated_at);

grant select, insert, update, delete on sign_in_failures to ${app_role};
