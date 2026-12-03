# P10 Quality Gate – Java Analysis (not yet accepted)

**Phase constraint:** P11 is blocked until the owner approves P10. A green CI or a
`COMPLETE` / `VERIFIED_LIMITED` run is not equivalent to P10 acceptance.

## Technical slices
| Slice | Outcome | Evidence | State |
| --- | --- | --- | --- |
| P10.1 | Java 21 AST parser in first-party read-only scanner, bounded input, no source execution; five rule signals | `JavaAstScanner`, `JavaAstScannerTest`, V12 syntax-skip coverage | Implemented; CI and owner verification pending |
| P10.2 | Rule accuracy and semantic grounding | Golden fixture corpus with positive/negative cases, symbol resolution, flow-sensitive SQL/resource evidence | Open |
| P10.3 | Coverage integrity / history | Per-file + per-rule manifest, partial/failed parse, checksum and immutable run version | Partially implemented, owner acceptance open |
| P10.4 | UX/remediation | Project Quality Dashboard, next actions, findings and file/rule filters | Implemented; owner acceptance open |
| P10.5 | End-to-end gate | CI regression, tenant auth, rollback/migration, bounded performance, malformed archive, real project demo | Open |

## P10.1 implementation caveats
- Five AST **signals** exist: unused import, dynamic SQL concatenation, suspected credential
  literal, approximate cyclomatic complexity and suspected unclosed resource.
- JavaParser AST is not a complete type solver, project build, taint analysis or interprocedural
  resource analysis. All detections are LOW confidence until rule-specific evidence supports stronger
  claims. No Java source is compiled or executed.
- Parse failure marks `SKIPPED_PARSE_ERROR`, and the run cannot claim complete Java file coverage.
- Runs record `p10-ast-1.0`; pre-existing runs keep `p10-lexical-1.0` and are **never rewritten**.
- ZIP ingest limits, source SHA-256 checks, tenant isolation and policy revision pinning remain mandatory.
- **Security gap:** AST currently executes within the API JVM, not a hardened independent worker.
  Production use of untrusted code at scale requires resource-isolated worker / sandbox,
  stress tests and failure containment before the full gate may close.

## Owner acceptance checklist (do not precheck)
- [ ] CI is green at exact latest commit (backend, frontend, browser).
- [ ] Owner uses one indexed Java ZIP and checks parser version `p10-ast-1.0`.
- [ ] Golden Java fixture with all five known signals produces findings with correct file/line.
- [ ] Good Java fixture (try-with-resources, parameterized SQL, non-secret literals) does not produce those false positives.
- [ ] Invalid Java source explicitly appears as `SKIPPED_PARSE_ERROR` and `INCOMPLETE`.
- [ ] Existing snapshot history and policy versions are unchanged.
- [ ] Owner checks the source-level file manifest, rule status, non-Java scope and findings.
- [ ] Performance and security negative cases are documented and verified.
- [ ] Owner explicitly accepts P10 and authorizes P11.

**Never replace the pending items with a synthetic pass or hide the analyzer limitations.**
