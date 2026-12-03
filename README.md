# Enterprise AI Code Intelligence & Risk Analysis Platform

**Current phase: P04 – Catalog Management (implementation and technical review)**. P00–P03 were accepted/tested by the owner. P04 introduces real organization-scoped PostgreSQL catalog data; code scanning and P05 Projects are still planned.

## Start with VS Code / Windows
```powershell
git fetch origin
git switch --track origin/feat/p04-database-catalog
```
If branch already exists locally: `git switch feat/p04-database-catalog` then `git pull --ff-only`.

Start in **four distinct PowerShell terminals** at the project root:
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```

Sign in at http://127.0.0.1:5173/#identity (P02). Use your P03 `ORG_OWNER` membership. Run `python scripts/dev/local_rbac.py show` to obtain Organization UUID. Open **http://127.0.0.1:5173/#catalog**, paste UUID and select **Tải danh mục**.

P04 Flyway migration automatically adds `sys_catalog_type`, `sys_catalog_item`, `v_sys_catalog` and audit. No destructive reset of the P03 DB is necessary. To test, create a type `PROGRAMMING_LANGUAGE`, add `JAVA`, edit it and deactivate it.

## Validate
```bash
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
python -m unittest discover -s tests -p 'test_*.py' -v
```
Maven integration tests require Docker/Testcontainers. Check GitHub Actions for full CI and Chrome screenshots.

## Documentation
- [Vietnamese P04 user guide](docs/guides/P04_CATALOG_WINDOWS.md)
- [P04 acceptance checklist](docs/acceptance/P04.md)
- [P04 catalog design and authorization](docs/database/P04_CATALOG_MODEL.md)
- [Project phase roadmap](docs/roadmap/PHASES.md)
- [AI handover state](.ai/state/CHECKPOINT.json)

**Security:** all catalog data is organization-scoped. A verified P03 role with `catalog:read` can read; only `catalog:manage` can write. This is a localhost development environment, not production certification.
