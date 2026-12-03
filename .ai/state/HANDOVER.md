# P08 SDD agent handover

Owner explicitly accepted P07. P08 `feat/p08-plugin-center-sandbox` derives from `feat/p05-organizations-projects` which already includes the merged P06/P07 history; `main` remains unchanged. PR must remain Draft until real Owner Keycloak acceptance.

## One real outcome and screen
Flyway V8 approved plugin registry, project-scoped `plugin:run` permission and immutable execution audit. Plugin Center at `/#plugins` lists the first-party metadata coverage contract, operator Docker readiness, and scoped execution history. GET requires project:read; POST requires plugin:run and CSRF. Request references P07 indexed snapshot, no direct source input.

## Runtime boundary
Docker metadata probe is disabled by default (BLOCKED is persisted). When explicitly enabled, it demands an image whose repository+SHA256 digest is operator-configured, without pulling it. Only fixed first-party python probe, 2 integers P07 metadata, no uploaded source, no user commands, no network/mount, read-only non-root, cap-drop, timeout, CPU/RAM/PID limit. This is a developer sandbox demonstration, not a certified external plugin host or analyzer. No P09/P10/P17 started.

## Verify
Run Maven with Docker Testcontainers and frontend check/test, GitHub Actions P08 and Chromium desktop/mobile. See `docs/acceptance/P08.md`, `docs/guides/P08_LOCAL_WINDOWS.md`, `docs/security/P08_PLUGIN_SANDBOX_THREAT_MODEL.md`. Never claim actual sandbox PASS without an operator-run pinned-image test. Never delete P03–P07 data or local quarantine directory.

## P08 technical verification checkpoint
On implementation commit `e4e5448`, 61/61 backend Maven/PostgreSQL tests, frontend TypeScript/Vite and Chromium desktop/mobile smoke passed in [P08 CI run 47049925483](https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/actions/runs/47049925483). PR #11 remains Draft and owner browser acceptance is NOT complete. No actual Docker image was run in CI; actual sandbox opt-in remains manual/operator-controlled. P09/P10 not started. Never call a blocked result an executed probe.


## P09 handover (2026-12-03, implementation committed; technical CI pending)
- Branch: `feat/p09-rule-policy-center`, based on P08 sandbox branch.
- P08 owner demonstrated a successful `METADATA_PROBE_OK` (59 files, 821ms). Keep P08 database and Docker source quarantine intact.
- V9 creates a fixed Java rule catalog, project profiles, versioned immutable revision tables, and `policy:manage` granted to Owner/Manager.
- API: `GET /policies/rules`, `GET /policies/profiles`, `POST /policies/profiles`, `PUT /policies/profiles/{id}`, `GET /policies/profiles/{id}/revisions` with project scoped auth and CSRF on writes.
- UI: `/#policies`, profile and rule toggles/severity with revision history. No Java analysis until P10.
- Tests: `PolicyIntegrationTest`, `frontend/tests/policy.test.mjs`, GitHub Actions `p09-rule-policies` and p09 browser smoke.
- Current state: tests authored, not yet verified PASS. Owner must run in real Keycloak session after CI green; do not claim completed.
- Non-goals: running untrusted source, dependency scanning, findings, AI analysis, P10.


## P10 handover (2026-12-03, CI pending)
- Branch: `feat/p10-java-analysis` from P09.
- Source: authorized P07 indexed P06 snapshot; checksum validation; read-only bounded data parsing; never compile, execute or import user classes.
- Persistence: V10 Java analysis run/findings including actor, tenant, immutable policy revision ID and analyzer version.
- Implemented heuristics: unused import, SQL literal concatenation, potential credential literal. No secrets in findings. LOW confidence.
- Unsupported P09 rules: complex methods, resource leaks; marked by PARTIAL when enabled.
- API route: `/api/v1/organizations/{orgId}/projects/{projectId}/java-analysis/runs` POST+GET; GET `/runs/{runId}/findings`.
- Frontend `/#java-analysis` with run history and findings.
- Tests: scanner unit, PostgreSQL integration tests, frontend contract and CI browser smoke; execution results must be verified before PASS claims.
- No P11 changes authorized.

## P10 user-friendly dashboard handover (UX redesign; owner acceptance pending)

- Existing `/#java-analysis` route now shows real project status, four KPIs, prioritized work queue, readable dropdowns, guided scan readiness, scoped run history, file/rule coverage inspector and searchable findings.
- Reuse: `useJavaWorkspaceScope`, `useJavaEvidence`, `useJavaAnalysisWorkspace` coordinate API calls. `analysisViewModel.projectActions` derives next actions from actual backend coverage, not fabricated scores.
- Separate UI components: `ProjectSetup`, `AnalysisSummary`, `HistoryPanel`, `CoverageEvidence`, `FindingsReview`. Responsive scoped CSS in `java-analysis.css`.
- Data correctness: selected run auto-selects its snapshot/policy; only a P07 index matching current snapshot enables scanning; no-Java or no-enabled-rule input is blocked with explanation.
- Security: P03 resource-scoped authenticated backend remains authoritative; frontend is only presentation. Never infer 'safe' from zero findings or mark unverified historical runs as PASS.
- Tests: `frontend/tests/java-analysis.test.mjs`, `p10_browser_smoke.py` extended to check key dashboard elements; latest branch CI and authenticated local acceptance still to be recorded.
- UX spec / acceptance: `docs/ux/P10_DASHBOARD_REDESIGN.md`. Do not start P11 without P10 owner approval.

## P10.1 AST upgrade handover (2026-12-03; not final P10 acceptance)

- Continue on branch `feat/p10-java-analysis`. **Do not start P11.**
- Dependency: `javaparser-core:3.28.2` pinned in `backend/pom.xml`.
- New `JavaAstScanner` parses Java 21 AST in-process and emits LOW-confidence signals for
  unused imports, dynamic SQL concatenation, likely secret literals, approximate complexity
  and possible resource lifetime errors. No source execution. Semantic interpretation and taint
  are NOT implemented yet; `JavaHeuristicScanner` remains for legacy tests, not active run path.
- `JavaAnalysisService` uses AST and marks syntax failures `SKIPPED_PARSE_ERROR`;
  Flyway `V12__java_ast_coverage.sql` updates evidence constraint without touching historical runs.
- New analysis runs are versioned `p10-ast-1.0`; legacy `p10-lexical-1.0` runs remain unchanged.
- Tests: `JavaAstScannerTest` unit/negative test cases, `JavaAnalysisIntegrationTest` updated for
  5/5 executed rules and failed parses. CI results must be verified at **latest commit**.
- UI: localized rule evidence labels distinguish AST from legacy lexical, and document that the AST
  is not semantic resolution or complete security analysis.
- Manual Windows guide: `docs/guides/P10_LOCAL_WINDOWS.md` section 6.
- Mandatory P10 closure gate: `docs/acceptance/P10_QUALITY_GATE.md`.

## P10.2 PMD integrated experimental engine (2026-12-03)

- Branch: `feat/p10-java-analysis`; P10 NOT closed; P11 BLOCKED.
- New Flyway V13: `java_pmd_run`, `java_pmd_finding` separate from legacy AST analysis and immutable P09 rules.
- API: GET `/java-analysis/pmd/config`, POST+GET `/java-analysis/pmd/runs`, GET `/java-analysis/pmd/runs/{id}/findings`. Requires tenant-scoped P03 `project:read` / `plugin:run`.
- Worker: `PmdDockerWorker` runs only when `P10_PMD_ENABLED=true` and `P10_PMD_IMAGE` is a valid pinned pmdcode/pmd@sha256 digest; Docker network off, read-only source, no shell, no build execution, nonroot, resource limits and 180s timeout. Without configured worker, API rejects execution (503).
- Ruleset: `config/java-analysis/P10_PMD_DEEP_RULESET.xml`. Excludes LoosePackageCoupling due to missing project-specific parameters, instead of ignoring PMD configuration errors.
- Java Analysis frontend: PmdEnginePanel shows opt-in gate, run history for selected snapshot and rule findings; separate from AST summary. `EXPERIMENTAL_OPT_IN` capability status is visible; Deep Scan gate remains NOT READY.
- Tests: PmdReportParserTest, negative tenant/disabled integration tests; GitHub Actions 47070757856 had backend **88/88** PASS, frontend PASS, PowerShell syntax PASS, real PMD Docker 7.29.0 found **10** violation signals on Java fixtures. Browser smoke was still running at the checkpoint review.
- Owner Windows guide: `docs/guides/P10_PMD_INTEGRATED_WINDOWS.md`.
- Caveats: actual PMD Docker run on user's Windows machine NOT yet confirmed. Native PMD JSON file enumeration is not proof all Java files were scanned. No full P09 mapping, per-rule multi-engine policy, Checkstyle, SpotBugs, CodeQL, semantic taint or production-grade isolated worker. Do not mark P10 complete until P10.5.

## P10.2 Checkstyle + Semgrep CE integrated source-only workers (2026-12-03)

- P10 branch `feat/p10-java-analysis`; **P10 remains open / P11 blocked**.
- V14 stores independent `java_source_engine_run` and `java_source_engine_finding` tenant-scoped evidence (snapshot SHA, tool image digest, actor, path/line/priority). Does not rewrite AST or PMD runs.
- New authenticated endpoint `/java-analysis/source-engines/{checkstyle|semgrep}/config|runs|runs/{id}/findings`. Read uses `project:read`; run requires `plugin:run`.
- Worker `SourceEngineDockerWorker`: explicit per-engine enabled flag, image digest pin, offline/no network, read-only rootfs, no-root, CPU/memory/PID limits, 180s execution cap, source mount read-only; Checkstyle JAR also requires SHA-256 match. Avoids running untrusted source in Spring Boot JVM.
- Checkstyle 14.5.0 all-in-one JAR + Temurin 21 JRE; Google Checks XML report parsed with DTD/XXE disabled. Primarily coding conventions, not security.
- Semgrep CE 1.185.0 + local `config/java-analysis/P10_SEMGREP_JAVA_RULES.yml`; limited to three Java security-signal rules, no Semgrep Pro or remote registry. JSON rules/signals normalized and raw snippets ignored.
- Dashboard has reusable `SourceEnginePanel` for each engine plus live readiness card and Vietnamese activation steps.
- Windows setup: `scripts/dev/setup-p10-source-engines.ps1`, operator guide `docs/guides/P10_ALL_ENGINES_WINDOWS.md`. Never auto install unapproved third-party images/JARs.
- CI workflow runs actual offline Semgrep + Checkstyle Docker scans. Synthetic fixture detected **2 Semgrep signals** and **77 Checkstyle violations** on 2026-12-03. Backend integration tests including tenant/disabled checks completed **93/93**, frontend tests and PowerShell syntax passed at earlier commit; confirm exact latest commit.
- SpotBugs/Find Security Bugs require opt-in isolated build + classpath, CodeQL needs license/query DB, SonarQube server/credentials, OpenRewrite requires human-approved patch workflow. P15 SCA/SBOM future.
- Remaining gate: operator Windows tests, P09 policy binding, per-engine file/rule evidence, benchmark, semantic taint, licensed build-aware engine and owner sign-off. P11 remains blocked.
