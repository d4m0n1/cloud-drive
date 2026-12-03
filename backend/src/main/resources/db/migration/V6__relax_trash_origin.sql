-- A trashed object keeps trashed_from_id so it can be restored to the original folder.
-- Permanently deleting that folder sets the column to null (on delete set null).
-- The object then stays in the trash and is restored to the root.

alter table nodes drop constraint ck_nodes_trash;

alter table nodes add constraint ck_nodes_trash check (
    (
        status = 'ACTIVE'
        and trashed_at is null
        and trashed_from_id is null
    )
    or (
        status = 'TRASHED'
        and parent_id is not null
        and trashed_at is null
        and trashed_from_id is null
    )
    or (
        status = 'TRASHED'
        and parent_id is null
        and trashed_at is not null
    )
);
