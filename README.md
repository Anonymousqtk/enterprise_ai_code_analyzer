# Enterprise AI Code Intelligence & Risk Analysis Platform

**Version:** 4.0 foundation | **Status:** Architecture and governance baseline; analysis services are NOT implemented.

A language-aware, evidence-driven code intelligence platform. It accepts ZIP projects, individual source files, authorized GitHub repositories/PRs, and code snippets; discovers languages and dependencies; chooses specialized analyzers; correlates findings; suggests remediations; and verifies fixes when permitted.

## Product goals
- Explain **what / where / why / impact / remediation / verification** for each finding.
- Analyze quality, architecture, logic, security, authorization, performance, SQL, dependencies, supply-chain, reuse, testing, IaC and compatibility.
- Coverage-aware results: never report full-project assurance from a single snippet or a failed analyzer.
- Safe by default: uploaded and remote source is untrusted; no arbitrary repository execution; no automatic push/merge.
- Vietnamese and English UX, traceable evidence, SARIF/PDF exports, token usage and plugin health.

## Current repository
This commit establishes **P00: specification, AI-agent governance and validation**. It does not claim to implement the end-user analyzer, JWT login, DB views or the dashboard.

## Read first
1. [Product spec](docs/product/PRODUCT_SPEC_V4.md)
2. [Architecture](docs/architecture/ARCHITECTURE.md)
3. [Delivery plan](docs/roadmap/PHASES.md)
4. [Agent rules](AGENTS.md) and [constitution](.ai/constitution.md)
5. [Work state](.ai/state/CHECKPOINT.json)

## Proposed technology (ADRs required before changes)
Java 21 / Spring Boot modular monolith, PostgreSQL + Flyway, TypeScript / React / Vite, analyzer workers isolated by sandbox, OpenAPI, OIDC/JWT, GitHub integration. Specialty tools are selected by language, framework, capability, license, prerequisites and coverage.

## Local P00 checks
```bash
python scripts/quality/check_repository.py
python -m unittest discover -s tests -p "test_*.py"
```

See [security model](docs/security/SECURITY_MODEL.md), [plugin SDK contract](docs/plugins/PLUGIN_CONTRACT.md), and [acceptance criteria](docs/acceptance/P00.md).
