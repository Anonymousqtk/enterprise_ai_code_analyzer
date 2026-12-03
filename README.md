# Enterprise AI Code Intelligence & Risk Analysis Platform

**Version:** 4.0 · **Current implementation:** P02 Identity & Authentication (in review); P01 accepted

The intended product is a multi-language, evidence-driven code intelligence and risk assessment platform. The implemented source includes P01 Spring Boot/React foundation and P02 OIDC/JWT authentication with fail-closed defaults. Real provider login requires IdP configuration; P03 authorization remains unimplemented. ZIP/GitHub source ingestion, analyzer plugins, security findings, AI review and remediation are future phases, **not implemented**.

## Start P01 Application Dashboard

Requires Java 21, Maven 3.9+, Node.js 22.12+ and Git.

```bash
git switch feat/p02-identity-authentication
mvn -f backend/pom.xml spring-boot:run
```

In a second terminal at the repository root:

```bash
npm ci --prefix frontend
npm run --prefix frontend dev
```

Open **http://127.0.0.1:5173/**. The dashboard calls the **real** `GET http://127.0.0.1:8080/api/v1/platform/status` through a Vite dev proxy. It shows **Offline** when backend is stopped.

Standalone backend checks:

```bash
curl -fsS http://127.0.0.1:8080/api/v1/platform/status
curl -fsS http://127.0.0.1:8080/actuator/health
```

## Verify P01

```bash
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
python scripts/quality/p01_contract.py
python scripts/quality/p01_browser_smoke.py
```

The browser integration test requires packaged backend jar, Chrome/Chromium and free ports 8080/5173. GitHub Actions automatically performs backend tests, TS compile, frontend tests and Chromium online/offline screenshots. See [P01 acceptance](docs/acceptance/P01.md).

## P02 login and identity

Default mode intentionally denies private APIs. To enable real login, configure a trusted external IdP as described in [P02 auth flow](docs/security/P02_AUTH_FLOW.md), set OIDC issuer/client ID/client secret/API audience outside Git and run with `SPRING_PROFILES_ACTIVE=oidc`. Open `http://127.0.0.1:5173/#identity` and choose OIDC login. The application never provisions default accounts or passwords. Logout is local session logout; external IdP SLO is not claimed.

## P00 Development Control Center

```bash
python -m http.server 8000
```

Open **http://localhost:8000/p00/**. This static view is a snapshot of P00 deliverables; not a deployed code analyzer. [P00 acceptance](docs/acceptance/P00.md).

## AI development continuity

```bash
python scripts/ai/state.py resume
python scripts/ai/state.py handover
```

Read [AGENTS.md](AGENTS.md), [checkpoint](.ai/state/CHECKPOINT.json) and [Lean SDD constitution](.ai/constitution.md). Do not reset dirty work or continue when git branch/ancestry does not match.

## Architecture and future phases

- [V4 product specification](docs/product/PRODUCT_SPEC_V4.md)
- [Architecture baseline and provisional P01 decision](docs/architecture/ADR_P01_IMPLEMENTATION.md)
- [P02 identity acceptance](docs/acceptance/P02.md)
- [P00–P23 roadmap](docs/roadmap/PHASES.md)
- [IAM/security threat model](docs/security/SECURITY_MODEL.md)
- [Plugin architecture and language candidates](docs/plugins/PLUGIN_CONTRACT.md)
- [Handover protocol](docs/ai/HANDOVER_PROTOCOL.md)

**Safety boundary:** P02 is a localhost development foundation. It does not implement role/resource authorization, tenant isolation, artifact processing or scanning. Do not expose sensitive actions or source content until subsequent security phases and ADR approval.
