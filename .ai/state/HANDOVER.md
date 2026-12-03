# P04 catalog management AI handover

User explicitly accepted P03. P04 branch `feat/p04-database-catalog` derives from P00–P03 foundation branch; main must remain unchanged.

## Implemented scope
- Flyway V3 `sys_catalog_type`, `sys_catalog_item`, `v_sys_catalog`, `sys_catalog_audit`, and `catalog:read`/`catalog:manage` authority assignments.
- PostgreSQL-backed catalog REST endpoints scoped by organization, checked through P03 AuthorizationGate; immutable business codes and optimistic locking; soft deletion and audit.
- React `/#catalog` real backend management UI and reusable CatalogSelect + shared CSRF.
- Testcontainers authorization/security/optimistic-update regression tests, frontend tests, CI and browser screenshots.
- Vietnamese Windows walkthrough `docs/guides/P04_CATALOG_WINDOWS.md`.

## Verification and next steps
Inspect actual GitHub Actions. Run `mvn -B -ntp -f backend/pom.xml clean verify` with Docker, `npm ci --prefix frontend`, `npm run --prefix frontend check`, `npm run --prefix frontend test`. Browser smoke `python scripts/quality/p04_browser_smoke.py` after Java package. Do not pretend source authoring proves build passed; do not start P05 or merge without signoff.

Check `AGENTS.md`, constitution, checkpoint, acceptance and branch diff. No hardcoded catalog values, dummy security grants, unreviewed dependencies or credential commits.

## Latest verified checks
P04 technical CI passed at commit `3303a20`: PostgreSQL Testcontainers, frontend, Chromium screenshot; inherited P00/P01/P02/P03 also passed. Draft PR #5 remains open; user has not yet manually accepted P04. Do not infer production approval or start P05. Owner should use `docs/guides/P04_CATALOG_WINDOWS.md` for authenticated CRUD/permission confirmation.
