# Enterprise AI Code Intelligence & Risk Analysis Platform

**P05 – Organizations & Projects** implementation, pending technical CI and owner browser acceptance. P00–P04 were accepted by owner and merged into `feat/v4-enterprise-foundation`. P06 is not started.

## Start P05 on Windows
```powershell
git fetch origin
git switch --track origin/feat/p05-organizations-projects
```
If the branch already exists locally: `git switch feat/p05-organizations-projects` then `git pull --ff-only`.

Run four separate terminals:
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```
Login at `http://127.0.0.1:5173/#identity` with your P03 ORG_OWNER. Open `http://127.0.0.1:5173/#projects` to see authorized organizations and projects. Existing P03/P04 data is preserved; Flyway V4 applies automatically without resetting PostgreSQL.

## P05 scope
- Authorized organization discovery and rename.
- Create, edit and soft-deactivate projects with optimistic version checks and audit.
- Organization/project resource scopes enforced by existing P03 IAM DB.
- New responsive Projects screen, negative cross-tenant security tests and CI.

## Verify
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Docker required for PostgreSQL Testcontainers.

- [Windows P05 guide](docs/guides/P05_PROJECTS_WINDOWS.md)
- [Acceptance criteria](docs/acceptance/P05.md)
- [Resource boundary model](docs/security/P05_RESOURCE_BOUNDARIES.md)
- [Roadmap](docs/roadmap/PHASES.md)

No public organization bootstrap, P06 ingestion, source scanning or production security certification in P05.
