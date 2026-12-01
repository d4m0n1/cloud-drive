create table email_tokens (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    type text not null,
    token_hash bytea not null,
    new_email text,
    new_password_hash text,
    expires_at timestamptz not null,
    created_at timestamptz not null,
    constraint uq_email_tokens_hash unique (token_hash),
    constraint uq_email_tokens_user_type unique (user_id, type),
    constraint ck_email_tokens_payload check (
        (type = 'EMAIL_CHANGE' and new_email is not null and new_password_hash is null)
        or (type = 'PASSWORD_CHANGE' and new_password_hash is not null and new_email is null)
        or (type not in ('EMAIL_CHANGE', 'PASSWORD_CHANGE') and new_email is null and new_password_hash is null)
    )
);
