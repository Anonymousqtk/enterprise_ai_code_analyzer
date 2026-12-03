# P10 Quality Gate – Java Analysis (not yet accepted)

**Phase constraint:** P11 is blocked until the owner approves P10. A green CI or a
`COMPLETE` / `VERIFIED_LIMITED` run is not equivalent to P10 acceptance.

## Technical slices
| Slice | Outcome | Evidence | State |
| --- | --- | --- | --- |
| P10.1 | Java 21 AST parser in first-party read-only scanner, bounded input, no source execution; five rule signals | `JavaAstScanner`, `JavaAstScannerTest`, V12 syntax-skip coverage | Implemented; CI and owner verification pending |
| P10.2 | Verified multi-engine deep Java analysis | Source-only PMD/Checkstyle workers; isolated bytecode SpotBugs/FSB; taint CodeQL/Semgrep where licensed; semantic and Spring/JPA analysis; rule accuracy corpus | PMD opt-in API/worker implemented experimentally; real runtime and full-engine gate OPEN |
| P10.3 | Coverage integrity / history | Per-file + per-rule manifest, partial/failed parse, checksum and immutable run version | Partially implemented, owner acceptance open |
| P10.4 | UX/remediation | Project Quality Dashboard, next actions, findings and file/rule filters | Implemented; owner acceptance open |
| P10.5 | End-to-end gate | CI regression, tenant auth, rollback/migration, bounded performance, malformed archive, real project demo | Open |

## P10.2 mandatory deep-analysis gate

**The current 5/5 AST rules DO NOT satisfy this gate.**

- [ ] External engines execute for real and record engine id/version/digest/exit code.
- [ ] Source-only workers (PMD, Checkstyle) are isolated and do not execute uploaded source.
- [ ] Bytecode engines run only under a permissioned, isolated build environment, or report BLOCKED.
- [ ] Security engine provides at least one tested cross-method source-to-sink taint trace.
- [ ] Golden test corpus includes null safety, concurrency, Spring authorization, JPA N+1, SQL injection, resource lifetime and safe controls. Unimplemented patterns are declared GAP.
- [ ] Quality results have project/rule/engine/file/line provenance, suppression history and deduplicated fingerprints.
- [ ] At least one real non-trivial Java project yields categorized findings beyond unused imports.
- [ ] Owner can see missing engine capabilities and run evidence with truthful quality-gate verdict.
- [ ] No “deep scan complete” if required classpath, engine license, worker, or build consent is missing.

**Engineering preview only:** `scripts/dev/run-p10-pmd-preview.ps1` can invoke actual PMD
in a pinned, offline Docker container against a local Java directory and produce
SARIF. It does NOT supply P10 API findings, P09 policy execution, authenticated
audit or file/rule coverage, so the PMD engine remains NOT_INTEGRATED.

Truth source: `config/java-analysis/P10_ENGINE_CAPABILITY_MATRIX.json`, which is
verified in CI by `scripts/quality/p10_engine_capabilities_gate.py`.
Implementation architecture: `docs/specs/P10_ENTERPRISE_JAVA_ANALYSIS_V2.md`.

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

## P10.2 PMD source-only API slice (experimental, not P10 acceptance)

- [x] Project-scoped POST `/pmd/runs`, GET history/config/findings with P03 permissions.
- [x] Separate Flyway V13 run and finding audit, image/digest/version/actor/source SHA.
- [x] PMD staged source-only via Docker: network disabled, no auto image pull, rootfs read-only,
  capabilities removed, bounded memory/CPU/PIDs, timeout, no source compilation.
- [x] PMD results normalized from native JSON; source text and raw violation messages are not persisted.
- [x] UI has explicit opt-in gate, PMD execution, history and prioritized findings.
- [ ] Docker PMD run and parser must PASS together on exact current commit.
- [ ] PMD coverage per-file cannot be declared complete based on JSON violations list.
- [ ] PMD rules still need mapping to immutable P09 profiles and centralized orchestrator.
- [ ] Checkstyle, build-aware SpotBugs/FSB, taint engine and remediation evidence remain open.
- [ ] User must verify run on an indexed Java snapshot using local Keycloak/RBAC.

Do not claim P10 COMPLETE, Deep Scan COMPLETE or any CWE/ASVS compliance solely from a PMD result.

## P10.2 Checkstyle and Semgrep CE source-only adapters (experimental)

- [x] V14 separately persists engine id, source SHA, image digest, actor and findings.
- [x] Authenticated API `/java-analysis/source-engines/{checkstyle|semgrep}/config|runs`,
  with `plugin:run` authorization, org/project isolation and no engine shell args from clients.
- [x] Checkstyle JRE Docker worker: image digest pinned, trusted JAR SHA-256, Google Checks,
  XML parser with DOCTYPE/XXE disabled. No source build.
- [x] Semgrep CE Docker worker: digest pinned, network disabled, metrics off, local Java YAML
  rules, JSON parser rejecting parse/config errors; *not* Pro interfile dataflow.
- [x] Frontend source engine panels show readiness, actual run history and findings separately.
- [ ] Positive Java fixtures detected by Semgrep/Checkstyle in latest exact-commit CI.
- [ ] Windows owner runs both source engines against an indexed Java project and reviews status.
- [ ] Rule selection must be bound to P09 immutable profiles; complete file manifest and
  full engine evidence must precede a Deep Scan COMPLETE claim.
- [ ] Higher-value bytecode/taint engines (SpotBugs, FSB, CodeQL), cross-engine correlation,
  classpath/security hardening and P10.5 owner acceptance remain OPEN.

Do not change P11 state. P15 Dependency-Check and CycloneDX are future-phase work.
