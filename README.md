# Enterprise AI Code Intelligence & Risk Analysis Platform

**P08 – Plugin Center & Sandbox Execution (developer proof; owner acceptance pending).** P07 Source Explorer is accepted. P08 branch `feat/p08-plugin-center-sandbox` is based on `feat/p05-organizations-projects` which includes merged P06 and P07. Main remains unchanged.

## Windows / VS Code
```powershell
git fetch origin
git switch --track origin/feat/p08-plugin-center-sandbox
```
Existing branch: `git switch feat/p08-plugin-center-sandbox` then `git pull --ff-only`.

Open four separate terminals and run:
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```

Sign in via `http://127.0.0.1:5173/#identity`. Open **`http://127.0.0.1:5173/#plugins`**. Choose the existing Organization, Project and a snapshot indexed by P07. Confirm the approved `atlas-metadata-probe` registry entry and click the metadata probe.

**Default security behavior**: Sandbox is disabled, so the API records `BLOCKED / SANDBOX_DISABLED`; the application NEVER runs arbitrary plugins on the backend host. A separate optional operator-approved Docker image pinned by SHA-256 can be supplied for a fixed first-party metadata-only probe (2 integer counts, no source mounted or transmitted). Docker image pull is disabled. See the Windows guide.

This is **not** Java code analysis, an external plugin Marketplace, source execution, signed image attestation, production-grade isolation or AI review. P09 policies and P10 Java checker are future phases.

## Tests
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```

- [P08 Windows setup and acceptance](docs/guides/P08_LOCAL_WINDOWS.md)
- [P08 acceptance tests](docs/acceptance/P08.md)
- [P08 sandbox security boundaries](docs/security/P08_PLUGIN_SANDBOX_THREAT_MODEL.md)
- [Roadmap](docs/roadmap/PHASES.md)
- [SDD agent handover](.ai/state/HANDOVER.md)
