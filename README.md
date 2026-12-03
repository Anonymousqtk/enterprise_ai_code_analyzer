# Enterprise AI Code Intelligence & Risk Analysis Platform

**Phase P03 — RBAC / Authority / Organization & Project Authorization**

P00 governance and P01 app foundation are accepted, and P02 OIDC authentication was tested by the owner. P03 adds PostgreSQL-backed authorization, not code-analyzer functionality.

## Run P03 on Windows + VS Code
Follow **[P03 step-by-step Windows guide](docs/guides/P03_LOCAL_ACCESS_WINDOWS.md)**.

Run in four separate PowerShell terminals after updating the P03 branch:

```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```

Once signed in at **http://127.0.0.1:5173/#identity**, copy your OIDC `Subject` and grant a first scoped owner in the local database using:
```powershell
python scripts/dev/local_rbac.py bootstrap --subject "SUBJECT_FROM_IDENTITY_SCREEN"
python scripts/dev/local_rbac.py show
```

Visit **http://127.0.0.1:5173/#access**, paste the Organization ID shown by `show` and load the live Role & Permission Matrix. No fake grants or browser-side authorization.

## What works
- JWT or OIDC login from P02 (external Keycloak local test profile).
- PostgreSQL + Flyway IAM schema, roles, authority assignments, organization/project scope.
- Read matrix/members, project access check, grant/revoke roles, auditable changes, block last owner removal.
- Fail-closed default and server-side permission enforcement; no user self-registration/granting.
- Integration tests for unauthorized access, org isolation, project mismatch, forged role claim and owner lockout.
- React Role & Permission Matrix, loading/error states and authority-aware API operations.

## What is out of scope
P04 business catalog management, P05 project lifecycle, P06 ingestion and real analyzers. P03 does not prove production-wide security (session clustering, policy admin approvals, provider logout, operational threat review).

## Checks
```bash
python -m unittest discover -s tests -p 'test_*.py' -v
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Backend integration tests start PostgreSQL using Testcontainers (Docker must be available). CI checks this on Linux.
