# Phased execution plan: one outcome + one demonstrable screen per phase

**Foundation branch delivers only P00 design/governance.** Later phases must be separately implemented/tested, not inferred complete.

| Phase | Verifiable outcome | Screen |
|---|---|---|
| P00 Lean SDD + repository | specifications, guardrails, handover and validation | Development Control Center (documented state for P00, UI later) |
| P01 App foundation | backend/frontend skeleton, health checks, pipeline | Application Dashboard |
| P02 Identity + JWT | OIDC login, validated tokens, lifecycle, user management | Login & Users |
| P03 Authorization | resource/tenant scoped RBAC, permission tests | Role Permission Matrix |
| P04 Catalog + DB | Flyway catalog tables, v_sys_catalog, API, audit | Catalog Management |
| P05 Organization + Projects | tenant and project membership/access controls | Projects |
| P06 Universal ingestion | secure ZIP/file/GitHub/snippet ingestion and source hashing | New Analysis |
| P07 Source intelligence | language/framework discovery, AST/index and dependency maps | Source Explorer |
| P08 Plugin registry | sandboxed workers, capability registry, health/coverage | Plugin Center |
| P09 Rule/policy engine | versioned rules and project policy snapshots | Rule & Policy Center |
| P10 Java analysis | Java quality/security adapters with evidence | Java Analysis |
| P11 C# analysis | Roslyn and supporting adapter coverage | C# Analysis |
| P12 Python analysis | Ruff/Bandit/etc with coverage | Python Analysis |
| P13 JS/TS analysis | ESLint/TS etc with coverage | JS/TS Analysis |
| P14 SQL analysis | SQLFluff/SQLGlot + plan evidence handling | SQL Analysis |
| P15 Supply chain | SBOM, CVE, secrets, provenance, EOL/license signals | Dependency Explorer |
| P16 Security & architecture | correlated evidence, RBAC findings, architecture issues | Security Center |
| P17 AI semantics | gated, scoped LLM hypotheses and root-cause explanations | Analysis Center |
| P18 Remediation | prioritized, risk-aware fix/upgrade plans and diff | Remediation Center |
| P19 Verification | authorized rescan/regression with immutable evidence | Verification Center |
| P20 Multi-model / GitHub | optional model comparison, PR context, MCP | Integration Center |
| P21 Reports | traceable PDF/SARIF exports | Report Center |
| P22 Observability/cost | scan metrics, audit, latency and token budget | Cost & Audit Center |
| P23 Production readiness | hardened deployment, benchmark and recovery tests | Release Dashboard |

### Acceptance per phase
Each phase requires: demo, executable checks, no security regression, documented assumptions/coverage, checked-in spec/ADR updates, checkpoint/handover and an actual UI screen or a **clearly labeled documentation-state prototype for P00 only**.

### Expansion
V4.1 Go/C/C++/PHP; V4.2 Kotlin/Rust/Ruby/Swift; V4.3 Scala/Dart/Shell/PowerShell with per-language verified tool/edition support.

### Quality evaluation
Precision, recall, F1, false positives, per-language coverage, root-cause validity, remediation success, regression, worker reliability/latency, plugin failure rate and observed token cost. Use labeled samples, OWASP Benchmark and NIST Juliet where applicable.
