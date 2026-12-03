# P03 AI handover

Branch: `feat/p03-rbac-authorization`, base `feat/v4-enterprise-foundation` (P02 merged). Main unchanged. User approved progression from P02.

Completed: PostgreSQL IAM migrations, issuer+subject authorization gate, scoped organization/project permissions, matrix/members endpoints, CSRF-protected grants/revokes with audit and last-owner guard, role UI, Testcontainers negative security tests, Windows local bootstrap scripts.

Verified CI P00/P01/P02/P03 + Keycloak at SHA 9eb8526. A final last-owner count hardening change must pass CI. Pending owner local browser bootstrap/grant/revoke and security signoff; P04 not started.

Run: `python scripts/ai/state.py resume` on the correct P03 branch, `mvn -B -ntp -f backend/pom.xml clean verify` (requires Docker), `npm ci --prefix frontend`, `npm run --prefix frontend check`, `npm run --prefix frontend test`. Review branch diff and `docs/acceptance/P03.md`. Do not reset dirty work, invent security approvals or use code review engines.

## Reported P03 navigation bug
User reported clicking Role & Permissions after login went to Overview. Reproduced by code inspection: first-load supports `#access`, hashchange did not. Fixed by a shared `pageFromHash` resolver in App.tsx and added a regression contract. Verify frontend CI and manually click menu and browser back/forward; do not claim user browser retest yet.
