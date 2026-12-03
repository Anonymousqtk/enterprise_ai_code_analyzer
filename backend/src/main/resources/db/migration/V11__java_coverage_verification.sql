-- P10 coverage evidence, append-only run-specific file/rule manifest.
-- Historical V10 runs do not have evidence and must be reported UNVERIFIED_LEGACY.
create table java_analysis_file_coverage (
 run_id uuid not null references java_analysis_run(id),
 path varchar(250) not null,
 status varchar(32) not null check(status in
   ('SCANNED','SKIPPED_TOO_LARGE','SKIPPED_BINARY','SKIPPED_FINDING_LIMIT','SKIPPED_SCANNER_LIMIT','SKIPPED_ENCODING')),
 primary key(run_id,path)
);
create table java_analysis_rule_coverage (
 run_id uuid not null references java_analysis_run(id),
 rule_code varchar(64) not null references policy_rule(code),
 rule_version integer not null check(rule_version > 0),
 status varchar(24) not null check(status in ('EXECUTED','DISABLED','UNSUPPORTED','NOT_RUN_NO_FILES')),
 primary key(run_id,rule_code)
);
create index ix_java_analysis_file_status on java_analysis_file_coverage(run_id,status);
