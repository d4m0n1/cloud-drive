create table sessions (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    token_hash bytea not null,
    ip inet not null,
    user_agent text not null,
    created_at timestamptz not null,
    last_seen_at timestamptz not null,
    expires_at timestamptz not null,
    constraint uq_sessions_token_hash unique (token_hash)
);

create index ix_sessions_user on sessions (user_id);
create index ix_sessions_expires on sessions (expires_at);
