# Enterprise AI Code Intelligence & Risk Analysis Platform

**P07 – Source Explorer** is being technically verified; owner already accepted P06 source ingestion. P07 is stacked on the P05 foundation that includes merged P06. No P08 sandbox, P10 Java checker or AI review is implemented.

## Windows / VS Code
```powershell
git fetch origin
git switch --track origin/feat/p07-source-explorer
```
Use `git switch feat/p07-source-explorer` and `git pull --ff-only` if the local branch exists.

Open four separate terminals:
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```
Sign in at `http://127.0.0.1:5173/#identity`. Open **`http://127.0.0.1:5173/#explorer`**. Choose the Organization UUID and active Project UUID from P05, then select an existing P06 snapshot and click **Lập chỉ mục snapshot**.

P07 produces a deterministic metadata-only lexical index of files, languages, lines, declarations and import/manifest references from quarantined snapshots. It verifies original SHA-256, does not extract ZIP to disk, run code, invoke AI or expose original source. It works with historic BYTEA snapshots and current file-backed quarantine.

## Verify
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```

- [P07 Vietnamese test guide](docs/guides/P07_LOCAL_WINDOWS.md)
- [P07 acceptance checklist](docs/acceptance/P07.md)
- [Phase roadmap](docs/roadmap/PHASES.md)
- [AI handover](.ai/state/HANDOVER.md)

Only use non-sensitive source with this local prototype. Production encrypted storage/malware/retention and true analyzer execution are future work.
