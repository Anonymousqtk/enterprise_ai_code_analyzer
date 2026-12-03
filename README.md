# Enterprise AI Code Intelligence & Risk Analysis Platform

**Version:** 4.0 · **Current phase:** P00 Development Foundation (review) · **Product runtime:** not implemented

A multi-language code intelligence and risk analysis platform, not just a code-review report generator. Analyze ZIP projects, files, authorized GitHub repositories/PRs and code snippets; choose specialist analyzers; surface quality, architectural, security, dependency and performance risks; recommend remediation with evidence and verification.

## Run the P00 Development Control Center
From repository root:
```bash
python -m http.server 8000
```
Open **http://localhost:8000/p00/**. This read-only dashboard demonstrates P00 governance, tracked artifacts, technical gates and architecture approvals. It is **not** a code analyzer or P01 application.

## Verify P00
```bash
python scripts/quality/check_repository.py
python scripts/quality/quality_gate.py
python -m unittest discover -s tests -p "test_*.py" -v
node --test tests/dashboard.test.mjs
python scripts/quality/browser_smoke.py
python scripts/ai/state.py resume
```
Requires Python 3.12+, Node.js 22+ (tests only), Git (resume/quality gate), no paid LLM/other runtime dependencies. CI runs these commands.

## Canonical documents
- [Product spec V4](docs/product/PRODUCT_SPEC_V4.md)
- [Architecture and ADR register](docs/architecture/ARCHITECTURE.md)
- [Security model and threat matrix](docs/security/THREAT_MODEL.md)
- [Plugin contract](docs/plugins/PLUGIN_CONTRACT.md)
- [P00–P23 roadmap](docs/roadmap/PHASES.md)
- [P00 acceptance](docs/acceptance/P00.md)
- [Quality gates and test matrix](docs/quality/P00_TEST_MATRIX.md)
- [Agent constitution and rules](AGENTS.md)
- [Handover and token policy](docs/ai/HANDOVER_PROTOCOL.md)

## AI agent workflow
```bash
python scripts/ai/state.py resume
python scripts/ai/state.py handover
```
Incoming agents must read AGENTS.md and checkpoint, inspect Git branch/diff, and avoid changing out-of-scope files. No implicit GitHub source writes.

## Product architecture (proposals, not implemented)
Java 21 / Spring Boot modular monolith; React TypeScript; PostgreSQL/Flyway; OIDC/JWT and resource/tenant RBAC; disposable sandboxed analyzer workers; dedicated analyzers for Java, C#, Python, JS/TS, SQL and staged other languages; optional governed LLM adapters. Relevant ADRs require approval before P01. No production-grade analyzer/security guarantee is made by P00.
