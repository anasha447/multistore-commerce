-- One row per mail the app means to send. The dedupe key makes an event delivered twice send one mail.
-- No address is kept: only a SHA-256 of it, to find a mail when someone asks.
create table sent_mail (
    id             bigint generated always as identity primary key,
    kind           varchar(40)  not null,
    recipient_hash varchar(64)  not null,
    subject        varchar(200) not null,
    dedupe_key     varchar(200) not null unique,
    status         varchar(10)  not null check (status in ('SENDING', 'SENT', 'FAILED')),
    error          varchar(500),
    created_at     timestamptz  not null,
    updated_at     timestamptz  not null
);
create index sent_mail_recipient on sent_mail (recipient_hash, created_at);

grant select, insert, update, delete on sent_mail to ${app_role};
