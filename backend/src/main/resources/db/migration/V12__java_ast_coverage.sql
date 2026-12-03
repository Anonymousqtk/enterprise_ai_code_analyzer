-- P10.1: support an explicitly unparsed Java file in V11 evidence.
-- Preserve historical runs, constraints and run status; only expand allowed skip reason.
alter table java_analysis_file_coverage
 drop constraint java_analysis_file_coverage_status_check;
alter table java_analysis_file_coverage
 add constraint java_analysis_file_coverage_status_check
 check(status in ('SCANNED','SKIPPED_TOO_LARGE','SKIPPED_BINARY',
 'SKIPPED_FINDING_LIMIT','SKIPPED_SCANNER_LIMIT','SKIPPED_ENCODING','SKIPPED_PARSE_ERROR'));
