# P03 AI handover

Branch: `feat/p03-rbac-authorization`, base `feat/v4-enterprise-foundation` (P02 merged). Main unchanged. User approved progression from P02.

Completed: PostgreSQL IAM migrations, issuer+subject authorization gate, scoped organization/project permissions, matrix/members endpoints, CSRF-protected grants/revokes with audit and last-owner guard, role UI, Testcontainers negative security tests, Windows local bootstrap scripts.

Pending: verify P03 CI on branch and PR, fix compilation and integration issues; run Keycloak browser login and provision original owner on machine; P04 not started.

Run: `python scripts/ai/state.py resume` on the correct P03 branch, `mvn -B -ntp -f backend/pom.xml clean verify` (requires Docker), `npm ci --prefix frontend`, `npm run --prefix frontend check`, `npm run --prefix frontend test`. Review branch diff and `docs/acceptance/P03.md`. Do not reset dirty work, invent security approvals or use code review engines.
