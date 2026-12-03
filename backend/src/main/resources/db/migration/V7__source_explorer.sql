-- P07: immutable, tenant-scoped lexical source index. Historic P06 snapshots stay untouched.
create table source_index (
    snapshot_id uuid primary key references source_snapshot(id),
    organization_id uuid not null references iam_organization(id),
    project_id uuid not null,
    sha256 char(64) not null,
    indexed_at timestamptz not null default now(),
    file_count integer not null check(file_count between 1 and 2000),
    line_count integer not null check(line_count >= 0),
    dependency_count integer not null check(dependency_count >= 0),
    unique(snapshot_id,organization_id,project_id)
);
create index ix_source_index_project on source_index(organization_id,project_id,indexed_at desc);

create table source_file_index (
    snapshot_id uuid not null,
    organization_id uuid not null,
    project_id uuid not null,
    path varchar(250) not null,
    language varchar(32) not null,
    byte_count integer not null check(byte_count >= 0),
    line_count integer not null check(line_count >= 0),
    symbol_count integer not null check(symbol_count >= 0),
    truncated boolean not null default false,
    primary key(snapshot_id,path),
    foreign key(snapshot_id,organization_id,project_id)
      references source_index(snapshot_id,organization_id,project_id)
      on delete cascade
);
create index ix_source_file_language on source_file_index(snapshot_id,language);

create table source_dependency_index (
    snapshot_id uuid not null,
    file_path varchar(250) not null,
    kind varchar(16) not null check(kind in ('IMPORT','MANIFEST')),
    reference varchar(240) not null,
    primary key(snapshot_id,file_path,kind,reference),
    foreign key(snapshot_id,file_path) references source_file_index(snapshot_id,path)
      on delete cascade
);
