-- P06 hardening: existing BYTEA snapshots remain readable as historic metadata;
-- new snapshots use project-scoped local quarantine object keys and null content.
alter table source_snapshot
    drop constraint if exists source_snapshot_byte_count_check;
alter table source_snapshot
    add constraint source_snapshot_byte_count_check
        check(byte_count > 0 and byte_count <= 20971520);
alter table source_snapshot
    drop constraint if exists source_snapshot_entry_count_check;
alter table source_snapshot
    add constraint source_snapshot_entry_count_check
        check(entry_count > 0 and entry_count <= 2000);
alter table source_snapshot add column storage_key varchar(80);
alter table source_snapshot alter column content drop not null;
alter table source_snapshot add constraint source_snapshot_storage_check
    check((storage_key is not null and content is null)
       or (storage_key is null and content is not null));
create unique index ux_source_snapshot_storage_key
    on source_snapshot(storage_key) where storage_key is not null;
