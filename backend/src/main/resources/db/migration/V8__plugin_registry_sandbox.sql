-- P08 registry/contract and immutable, scoped execution-audit records.
insert into iam_permission(code,description)
values ('plugin:run','Execute an approved sandbox probe on indexed project metadata')
on conflict(code) do nothing;
insert into iam_role_permission(role_id,permission_id)
select r.id,p.id from iam_role r cross join iam_permission p
where p.code='plugin:run' and r.code in ('ORG_OWNER','ORG_MANAGER','DEVELOPER')
on conflict do nothing;

create table plugin_registry (
 id varchar(64) primary key,
 version varchar(32) not null,
 display_name varchar(120) not null,
 entrypoint varchar(80) not null,
 capability varchar(48) not null,
 coverage_language varchar(32) not null,
 trust_state varchar(16) not null check(trust_state in ('APPROVED','DISABLED')),
 enabled boolean not null default true,
 created_at timestamptz not null default now()
);
insert into plugin_registry(id,version,display_name,entrypoint,capability,
                            coverage_language,trust_state,enabled)
values ('atlas-metadata-probe','1.0.0','ATLAS Metadata Coverage Probe',
        'builtin:metadata-probe','INDEX_METADATA','ALL','APPROVED',true)
on conflict(id) do nothing;

create table plugin_sandbox_run (
 id uuid primary key,
 organization_id uuid not null,
 project_id uuid not null,
 snapshot_id uuid not null,
 plugin_id varchar(64) not null references plugin_registry(id),
 plugin_version varchar(32) not null,
 indexed_sha256 char(64) not null,
 actor_issuer varchar(512) not null,
 actor_subject varchar(256) not null,
 status varchar(16) not null check(status in ('PASS','FAILED','BLOCKED')),
 reason varchar(80) not null,
 input_files integer not null,
 input_lines integer not null,
 duration_ms integer not null check(duration_ms between 0 and 60000),
 created_at timestamptz not null default now(),
 foreign key(snapshot_id,organization_id,project_id)
   references source_index(snapshot_id,organization_id,project_id)
);
create index ix_plugin_runs_scope
 on plugin_sandbox_run(organization_id,project_id,created_at desc);
