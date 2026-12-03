# P02 AI handover

Parent branch: `feat/v4-enterprise-foundation`, containing merged/accepted P01. Working branch: `feat/p02-identity-authentication`. `main` is unchanged.

## Scope
Spring Boot OIDC login/session + validated JWT resource server; csrf-protected logout, safe profile API; React Identity page using real API; tests/CI. P03 IAM/RBAC roles, DB user catalog, tenant/object permissions are explicitly out of scope.

## Start
Read `AGENTS.md`, constitution, checkpoint, `docs/acceptance/P02.md`, `docs/security/P02_AUTH_FLOW.md`; inspect branch and dirty work via `python scripts/ai/state.py resume`. No reset/force push.

## Tests
`mvn -B -ntp -f backend/pom.xml clean verify`
`npm ci --prefix frontend && npm run --prefix frontend check && npm run --prefix frontend test`
`python scripts/quality/p01_browser_smoke.py` only after packaging backend.

A real OIDC provider must be configured from secrets outside repository. Default profile is deny-by-default; do not claim complete authentication integration without live OIDC authorization code flow. Do not auto-advance to P03.
