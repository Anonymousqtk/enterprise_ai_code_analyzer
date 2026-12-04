-- Real isolated OWASP execution has a distinct status, including blocked/failed outcomes.
alter table java_external_engine_run
 drop constraint if exists java_external_engine_run_status_check;
alter table java_external_engine_run
 add constraint java_external_engine_run_status_check
 check(status in ('EXTERNAL_UNVERIFIED','SUCCEEDED_LIMITED','BLOCKED','FAILED','TIMED_OUT'));
alter table java_external_engine_run
 add column artifact_count integer not null default 0 check(artifact_count>=0);
alter table java_external_engine_run
 add column failure_reason varchar(160);
