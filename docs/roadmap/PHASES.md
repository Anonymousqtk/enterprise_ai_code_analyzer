# Project delivery: one verifiable result and one screen per phase

P00 is the **development governance stage**. It has a real read-only Development Control Center and automated checks; it **does not** implement production application code. P01 and P02 were tested/accepted by the owner and merged into the foundation branch. P03 was tested and accepted by the project owner. P04 Catalog Management was tested and accepted by the owner; P05 Projects was tested and accepted by the owner. P06 secure source intake was accepted by the owner. P07 Source Explorer and the P08 metadata probe were accepted by the owner after a real Docker PASS in local development. P09 Rule & Policy Center was advanced by the owner after confirming policy revision v1 persisted; P10 Java lexical-analysis MVP is implemented on a feature branch and undergoing CI and owner acceptance. P11 onward remain planned.

| Phase | Outcome | Screen |
|---|---|---|
| P00 | Lean SDD rules, specs, checkpoint/agent handover, quality CI, design foundation | **Development Control Center** (static demo) |
| P01 (technical review) | Java/TS app foundation, real health APIs, build pipeline, responsive app shell | **Application Dashboard** |
| P02 (implementation) | External OIDC, server-held session, validated bearer JWT, CSRF/logout, negative auth tests | **Identity & Login** |
| P03 (implementation) | PostgreSQL IAM, scoped grants and revocations, audit, negative cross-tenant tests | **Role & Permission Matrix** |
| P04 (implementation) | Organization-scoped Catalog DB/view/Flyway, RBAC read/manage, audit and optimistic updates | **Catalog Management** |
| P05 (implementation) | Organization discovery/rename and project CRUD, real resource-scoped authorization, optimistic version and audit | **Projects & Organizations** |
| P06 (implementation) | Bounded ZIP/file/snippet and pinned public GitHub snapshot intake, project-scoped quarantine + integrity | **New Analysis** |
| P07 (implementation) | Safe lexical language discovery, file/line/symbol metadata, import and manifest reference indexing from P06 snapshots | **Source Explorer** |
| P08 (implementation) | Approved plugin registry, metadata coverage contracts, opt-in fail-closed Docker sandbox probe and project-scoped execution audit | **Plugin Center** |
| P09 | Versioned rules/profiles/policy snapshots | Rule & Policy Center |
| P10 | Java checkers, evidence and tests | Java Analysis |
| P11 | C# analyzers and coverage | C# Analysis |
| P12 | Python analyzers and coverage | Python Analysis |
| P13 | JS/TS analyzers and coverage | JS/TS Analysis |
| P14 | SQL/DB analysis and plan handling | SQL Analysis |
| P15 | SBOM/advisories/secret signals | Dependency Explorer |
| P16 | Security, architecture and authorization correlation | Security Center |
| P17 | Optional governed AI semantic analysis | Analysis Center |
| P18 | Root-cause remediation options and reviewed patch proposals | Remediation Center |
| P19 | Approved tests, rescan and regression validation | Verification Center |
| P20 | GitHub / model integrations | Integration Center |
| P21 | Evidenced PDF and SARIF export | Report Center |
| P22 | Cost, tokens, audit and monitoring | Cost & Audit Center |
| P23 | Benchmarks, recovery and production hardening | Release Dashboard |

Expansion: V4.1 Go/C/C++/PHP; V4.2 Kotlin/Rust/Ruby/Swift; V4.3 Scala/Dart/Shell/PowerShell; all conditional on verified tool support and licenses.

Every phase ends with a demonstrable screen, accepted spec, executable tests, authorization assessment, Git checkpoint and handover. Never mark planned features as implemented solely based on docs.
