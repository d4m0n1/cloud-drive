create table public_links (
    id uuid primary key,
    node_id uuid not null references nodes (id) on delete cascade,
    token text not null,
    created_at timestamptz not null,
    constraint uq_public_links_node unique (node_id),
    constraint uq_public_links_token unique (token)
);

create table access_grants (
    id uuid primary key,
    node_id uuid not null references nodes (id) on delete cascade,
    grantee_id uuid references users (id) on delete cascade,
    grantee_email text,
    expires_at timestamptz,
    created_at timestamptz not null,
    constraint ck_access_grants_grantee check (
        (grantee_id is not null and grantee_email is null and expires_at is null)
        or (grantee_id is null and grantee_email is not null and expires_at is not null)
    ),
    constraint uq_access_grants_node_user unique (node_id, grantee_id),
    constraint uq_access_grants_node_email unique (node_id, grantee_email)
);

create index ix_access_grants_grantee on access_grants (grantee_id);
create index ix_access_grants_email on access_grants (grantee_email) where grantee_email is not null;
create index ix_access_grants_expires on access_grants (expires_at) where expires_at is not null;
