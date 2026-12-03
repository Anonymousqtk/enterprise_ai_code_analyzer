# Enterprise AI Code Intelligence & Risk Analysis Platform

**Phase P02 — Authentication foundation**, pending live browser/provider acceptance. P00 governance + P01 Spring Boot/React application foundation remain unchanged. P03 RBAC/permissions and real code analyzers are not implemented.

## Easiest start for Windows/VS Code: local Keycloak test

**[Đọc hướng dẫn từng bước bằng tiếng Việt](docs/guides/P02_LOCAL_LOGIN_WINDOWS.md)**. You do not need to register a public OIDC account.

From three separate PowerShell terminals in the repository root:

```powershell
git fetch origin
git switch feat/p02-identity-authentication
./scripts/dev/start-keycloak.ps1
```

```powershell
./scripts/dev/start-backend.ps1
```

```powershell
./scripts/dev/start-frontend.ps1
```

Open **http://127.0.0.1:5173/#identity**, then click **Đăng nhập với OIDC**. Obtain the *randomly generated local-only* username/password with:
```powershell
python scripts/dev/local_idp.py show
```

See the Vietnamese guide for prerequisites, startup checks, browser steps, logout, troubleshooting and stopping containers. No passwords are included in git. A Keycloak dev container is not a production IdP.

## Verification
```bash
python -m unittest discover -s tests -p "test_*.py" -v
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
python scripts/dev/local_idp.py check
python scripts/dev/verify-keycloak.py
```

Live Keycloak/backend checks require the respective processes running. GitHub Actions verifies repository contracts and identity unit tests; external IdP and authorization tests require separate acceptance.

## Project documents
- [P02 acceptance](docs/acceptance/P02.md)
- [P02 authorization flow and security limitations](docs/security/P02_AUTH_FLOW.md)
- [P00/P01/P02 roadmap](docs/roadmap/PHASES.md)
- [AGENTS.md](AGENTS.md) and [.ai checkpoint](.ai/state/CHECKPOINT.json)
- [Product V4 specification](docs/product/PRODUCT_SPEC_V4.md)

## Safety
Default Spring profile fails closed. `oidc` is explicit. Backend serves loopback only; local Keycloak binds 127.0.0.1 only. No production tenant access rules, no analyzer execution and no source content uploads until future authorized phases.
