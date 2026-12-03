-- P10: deterministic, bounded Java lexical analysis against an immutable P09 revision.
create table java_analysis_run (
 id uuid primary key,
 organization_id uuid not null,
 project_id uuid not null,
 snapshot_id uuid not null,
 source_sha256 char(64) not null,
 policy_profile_id uuid not null,
 policy_revision_id uuid not null,
 policy_version integer not null check(policy_version>0),
 analyzer_version varchar(20) not null,
 status varchar(16) not null check(status in ('COMPLETE','PARTIAL')),
 java_files integer not null check(java_files>=0),
 scanned_files integer not null check(scanned_files>=0),
 skipped_files integer not null check(skipped_files>=0),
 finding_count integer not null check(finding_count>=0),
 actor_issuer varchar(512) not null,
 actor_subject varchar(256) not null,
 created_at timestamptz not null default now(),
 foreign key(snapshot_id,organization_id,project_id)
   references source_index(snapshot_id,organization_id,project_id),
 foreign key(policy_profile_id,organization_id,project_id)
   references policy_profile(id,organization_id,project_id),
 foreign key(policy_revision_id,policy_profile_id)
   references policy_revision(id,profile_id)
);
create index ix_java_analysis_scope on java_analysis_run(organization_id,project_id,created_at desc);
create table java_analysis_finding (
 id uuid primary key,
 run_id uuid not null references java_analysis_run(id),
 rule_code varchar(64) not null references policy_rule(code),
 rule_version integer not null,
 severity varchar(16) not null,
 path varchar(250) not null,
 line_number integer not null check(line_number>0),
 description varchar(300) not null,
 evidence_kind varchar(40) not null,
 confidence varchar(16) not null check(confidence in ('LOW','MEDIUM')),
 unique(run_id,rule_code,path,line_number)
);
create index ix_java_finding_run on java_analysis_finding(run_id,rule_code,path,line_number);
