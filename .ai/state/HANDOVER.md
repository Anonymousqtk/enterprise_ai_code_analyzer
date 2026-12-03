# P07 SDD agent handover

Owner explicitly accepted P06. P07 branch `feat/p07-source-explorer` derives from `feat/p05-organizations-projects`, which includes P06 PR #7 merged. Do not change main or start P08.

P07 scope: Flyway V7 immutable metadata-only snapshot index; org+project scoped source tree, language/line/symbol counts and lexical import/manifest references; source bytes read from existing P06 local quarantine or legacy BYTEA, SHA-256 verified. Source Explorer at `/#explorer`, existing P06 Code Analysis upload stays at `/#analysis`. No extraction, execution, generated findings or AI; future P08 plugin sandbox and P10 Java checker are separate phases.

Verify with Maven+Docker Testcontainers, frontend typecheck/test, Chromium desktop/mobile and P00-P06 regression. Read `docs/acceptance/P07.md` and `docs/guides/P07_LOCAL_WINDOWS.md`. Fix actual CI failures, do not claim owner acceptance before real browser test. Production encrypted storage and TTL are not solved by P07.

## P07 Technical CI verification
On source commit `0a0ae51`, backend verification passed **54/54 tests**, frontend TypeScript/Vite/contract tests passed, and Chromium desktop/mobile route smoke passed; screenshots stored in run [47048182246](https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/actions/runs/47048182246). P05/P06 regression checks also passed. P07 PR #9 remains Draft pending the owner's authenticated manual test using the actual P06 snapshot.

No P08 execution, full AST, dependency version resolution, analyzer findings or AI review in P07. Do not confuse lexical metadata with semantic parsing. Keep the local quarantine source directory and PostgreSQL volumes intact.
