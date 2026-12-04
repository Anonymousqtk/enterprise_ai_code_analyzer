-- Checkstyle may report file-level violations with no line. Zero means unspecified,
-- not source line 1. Preserve original location semantics without fake evidence.
alter table java_source_engine_finding
  drop constraint if exists java_source_engine_finding_line_number_check;
alter table java_source_engine_finding
  add constraint java_source_engine_finding_line_number_check check (line_number >= 0);
