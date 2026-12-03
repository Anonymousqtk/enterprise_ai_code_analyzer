-- P10.2: separately attested PMD source-only worker scans. Do not conflate with AST policy runs.
create table java_pmd_run (
 id uuid primary key,
 organization_id uuid not null,
 project_id uuid not null,
 snapshot_id uuid not null,
 snapshot_sha256 char(64) not null,
 engine_version varchar(80) not null,
 engine_image varchar(160) not null,
 status varchar(24) not null check(status in ('SUCCEEDED','FAILED','TIMED_OUT')),
 java_files integer not null check(java_files >= 0),
 examined_files integer not null check(examined_files >= 0),
 finding_count integer not null check(finding_count >= 0),
 error_reason varchar(200),
 actor_issuer varchar(512) not null,
 actor_subject varchar(256) not null,
 created_at timestamptz not null default now(),
 foreign key(snapshot_id,organization_id,project_id)
  references source_index(snapshot_id,organization_id,project_id)
);
create index ix_java_pmd_scope on java_pmd_run(organization_id,project_id,created_at desc);
create table java_pmd_finding (
 id uuid primary key,
 run_id uuid not null references java_pmd_run(id),
 native_rule varchar(120) not null,
 path varchar(250) not null,
 line_number integer not null check(line_number>0),
 priority integer not null check(priority between 1 and 5),
 description varchar(300) not null,
 evidence_kind varchar(40) not null default 'PMD_SOURCE_RULE',
 unique(run_id,native_rule,path,line_number)
);
create index ix_java_pmd_findings on java_pmd_finding(run_id,path,line_number);
