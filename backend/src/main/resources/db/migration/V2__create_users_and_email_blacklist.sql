create table users (
                       id uuid primary key,
                       email text not null,
                       nickname text not null,
                       password_hash text not null,
                       role text not null default 'USER',
                       locale text not null default 'ru',
                       email_confirmed_at timestamptz,
                       blocked_until timestamptz,
                       block_reason text,
                       base_quota_bytes bigint not null,
                       used_bytes bigint not null default 0,
                       created_at timestamptz not null,
                       updated_at timestamptz not null,
                       constraint uq_users_email unique (email),
                       constraint ck_users_block check ((blocked_until is null) = (block_reason is null)),
                       constraint ck_users_quota check (base_quota_bytes >= 0 and used_bytes >= 0)
);

create unique index uq_users_nickname on users (lower(nickname));

create index ix_users_unconfirmed on users (created_at) where email_confirmed_at is null;

create table email_blacklist (
                                 email text primary key,
                                 reason text not null,
                                 created_by uuid not null,
                                 created_at timestamptz not null
);