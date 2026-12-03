# P01 handover

Branch: `feat/p01-application-foundation`; base branch: `feat/v4-enterprise-foundation` (stacked PR). Main remains unchanged.

Scope: Java 21 Spring Boot 4.0.10 `backend/`, React/TypeScript/Vite 8 `frontend/`, real status API + status dashboard, CI and tests. No user auth, DB, analyzers, source upload or PDF.

Read AGENTS.md, `.ai/constitution.md`, `.ai/state/CHECKPOINT.json`, `docs/acceptance/P01.md`, `docs/architecture/ADR_P01_IMPLEMENTATION.md`, relevant source and tests. Run `python scripts/ai/state.py resume` on the correct checked-out P01 branch. Never run it against detached PR merge refs.

Validation commands: `mvn -B -f backend/pom.xml clean verify`, `npm ci --prefix frontend`, `npm run --prefix frontend check`, `npm run --prefix frontend test`, `python scripts/quality/p01_contract.py`, `python scripts/quality/check_repository.py`.

P00 approval and runtime security ADRs remain owner-signoff pending. Do not start P02 and do not change main, merge stacked branches or mark unrun tests as completed.
