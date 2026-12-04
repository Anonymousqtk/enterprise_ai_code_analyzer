-- External reports are not independent proof that the linked snapshot was scanned.
create table java_external_engine_run (
 id uuid primary key,organization_id uuid not null,project_id uuid not null,
 snapshot_id uuid not null,snapshot_sha256 char(64) not null,
 engine_id varchar(32) not null check(engine_id in ('sonarqube','dependency-check')),
 status varchar(32) not null check(status='EXTERNAL_UNVERIFIED'),
 finding_count integer not null check(finding_count>=0),
 actor_issuer varchar(512) not null,actor_subject varchar(256) not null,
 created_at timestamptz not null default now(),
 foreign key(snapshot_id,organization_id,project_id)
  references source_index(snapshot_id,organization_id,project_id)
);
create index ix_external_run_scope on java_external_engine_run
 (organization_id,project_id,engine_id,created_at desc);
create table java_external_engine_issue (
 id uuid primary key,run_id uuid not null references java_external_engine_run(id),
 rule_id varchar(100) not null,reference_path varchar(250) not null,
 severity varchar(20) not null,evidence_kind varchar(30) not null
);
create index ix_external_issue_run on java_external_engine_issue(run_id);
