# Enterprise AI Code Intelligence & Risk Analysis Platform

**P06 – Secure Source Ingestion (20 MiB streaming upgrade; technical CI verified, owner acceptance pending).** P05 was accepted by owner. P06 branch is stacked on P05; PR #6 remains open, `main` untouched. P07 language discovery is not implemented.

## Run on Windows + VS Code
```powershell
git fetch origin
git switch --track origin/feat/p06-secure-source-ingestion
```
Existing branch: `git switch feat/p06-secure-source-ingestion` and `git pull --ff-only`.

Open separate terminals:
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```
Log in to Keycloak at http://127.0.0.1:5173/#identity with a P03/P05 ORG_OWNER. Open http://127.0.0.1:5173/#analysis. Select the existing Organization and an active Project from P05, then import a sample `.java` file, safe ZIP (up to 20 MiB), code snippet or a **public GitHub repo pinned to 40-char commit SHA**.

The source is saved as a **QUARANTINED snapshot** with SHA-256. New source payloads are staged via bounded streaming into gitignored local disk `.local/source-quarantine`; PostgreSQL retains metadata and audit (old BYTEA snapshots preserved by additive Flyway V6). Limits: 20 MiB source, 100 MiB decompressed ZIP, 2,000 entries. No code is executed or analyzed. This local dev filesystem is **not encrypted production object storage**; use non-sensitive demo source only.

## Run tests
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Docker required for PostgreSQL Testcontainers.

- [P06 Windows guide](docs/guides/P06_LOCAL_WINDOWS.md)
- [P06 acceptance](docs/acceptance/P06.md)
- [Threat model](docs/security/P06_INGESTION_THREAT_MODEL.md)
- [Roadmap](docs/roadmap/PHASES.md)
- [State checkpoint](.ai/state/CHECKPOINT.json)
