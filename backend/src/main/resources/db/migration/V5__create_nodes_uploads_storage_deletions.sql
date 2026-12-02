create table nodes (
    id uuid primary key,
    owner_id uuid not null references users (id) on delete cascade,
    parent_id uuid,
    type text not null,
    name text not null,
    size_bytes bigint,
    content_type text,
    storage_key text,
    status text not null default 'ACTIVE',
    trashed_at timestamptz,
    trashed_from_id uuid,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_nodes_id_owner unique (id, owner_id),
    constraint fk_nodes_parent foreign key (parent_id, owner_id) references nodes (id, owner_id),
    constraint fk_nodes_trashed_from foreign key (trashed_from_id) references nodes (id) on delete set null,
    constraint ck_nodes_type_enum check (type in ('FOLDER', 'FILE')),
    constraint ck_nodes_status check (status in ('ACTIVE', 'TRASHED')),
    constraint ck_nodes_type check (
        (type = 'FOLDER'
            and size_bytes is null
            and content_type is null
            and storage_key is null)
        or
        (type = 'FILE'
            and size_bytes is not null
            and size_bytes >= 0
            and content_type is not null
            and storage_key is not null)
    ),
    constraint ck_nodes_root check (
        parent_id is not null
        or trashed_at is not null
        or (type = 'FOLDER' and name = '')
    ),
    constraint ck_nodes_name check (
        name <> ''
        or (parent_id is null and trashed_at is null)
    ),
    constraint ck_nodes_trash check (
        (trashed_at is null and trashed_from_id is null)
        or (
            trashed_at is not null
            and trashed_from_id is not null
            and parent_id is null
            and status = 'TRASHED'
        )
    )
);

create unique index uq_nodes_parent_name on nodes (parent_id, lower(name));
create unique index uq_nodes_root on nodes (owner_id) where parent_id is null and trashed_at is null;
create unique index uq_nodes_storage_key on nodes (storage_key) where storage_key is not null;

create index ix_nodes_owner on nodes (owner_id);
create index ix_nodes_trash on nodes (owner_id, trashed_at) where trashed_at is not null;
create index ix_nodes_trashed_from on nodes (trashed_from_id) where trashed_from_id is not null;
create index ix_nodes_recent_files on nodes (created_at) where type = 'FILE';

create table uploads (
    id uuid primary key,
    owner_id uuid not null references users (id) on delete cascade,
    parent_id uuid references nodes (id) on delete set null,
    name text not null,
    size_bytes bigint not null,
    content_type text not null,
    storage_key text not null,
    expires_at timestamptz not null,
    created_at timestamptz not null,
    constraint uq_uploads_storage_key unique (storage_key),
    constraint ck_uploads_size check (size_bytes >= 0)
);

create index ix_uploads_owner on uploads (owner_id);
create index ix_uploads_parent on uploads (parent_id);
create index ix_uploads_expires on uploads (expires_at);

create table storage_deletions (
    id bigint generated always as identity primary key,
    storage_key text not null,
    size_bytes bigint not null,
    attempts integer not null default 0,
    next_attempt_at timestamptz not null default now(),
    last_error text,
    created_at timestamptz not null,
    constraint uq_storage_deletions_key unique (storage_key),
    constraint ck_storage_deletions_size check (size_bytes >= 0),
    constraint ck_storage_deletions_attempts check (attempts >= 0)
);

create index ix_storage_deletions_next on storage_deletions (next_attempt_at);

-- Existing users from before this migration get a root folder.
insert into nodes (id, owner_id, parent_id, type, name, status, created_at, updated_at)
select gen_random_uuid(), u.id, null, 'FOLDER', '', 'ACTIVE', u.created_at, u.created_at
from users u
where not exists (
    select 1
    from nodes n
    where n.owner_id = u.id
      and n.parent_id is null
      and n.trashed_at is null
);
