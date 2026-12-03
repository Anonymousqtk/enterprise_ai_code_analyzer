-- Independently attested optional source-only workers. Historical AST/PMD runs are immutable.
create table java_source_engine_run (
 id uuid primary key, organization_id uuid not null, project_id uuid not null,
 snapshot_id uuid not null, snapshot_sha256 char(64) not null,
 engine_id varchar(32) not null check(engine_id in ('checkstyle','semgrep')),
 engine_version varchar(80) not null, image_digest varchar(170) not null,
 status varchar(20) not null check(status in ('SUCCEEDED','FAILED','TIMED_OUT')),
 java_files integer not null check(java_files>=0),
 evidence_files integer not null check(evidence_files>=0),
 finding_count integer not null check(finding_count>=0),
 failure_reason varchar(160),
 actor_issuer varchar(512) not null, actor_subject varchar(256) not null,
 created_at timestamptz not null default now(),
 foreign key(snapshot_id,organization_id,project_id)
  references source_index(snapshot_id,organization_id,project_id)
);
create index ix_java_source_engine_scope on java_source_engine_run(organization_id,project_id,engine_id,created_at desc);
create table java_source_engine_finding (
 id uuid primary key, run_id uuid not null references java_source_engine_run(id),
 native_rule varchar(160) not null, path varchar(250) not null,
 line_number integer not null check(line_number>0), priority integer not null check(priority between 1 and 5),
 description varchar(300) not null, evidence_kind varchar(40) not null,
 unique(run_id,native_rule,path,line_number)
);
create index ix_java_source_engine_finding_run on java_source_engine_finding(run_id);
