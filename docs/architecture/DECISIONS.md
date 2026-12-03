# Architecture decision register — explicit proposed defaults

This document records **proposals**, not acceptance by the project owner. Enter accepted/rejected/deferred and rationale before the related implementation starts. No security-sensitive change is automatically approved because a proposal appears here.

| ID | Question | Proposed default & rationale | Owner status |
|---|---|---|---|
| ADR-001 | Backend/module boundaries | Java 21 Spring Boot modular monolith + isolated analyzer workers; avoids premature microservices | proposed |
| ADR-002 | Frontend | React TypeScript, reusable accessible components, VI/EN; matches analysis dashboard workload | proposed |
| ADR-003 | DB | PostgreSQL + Flyway, normalized catalog and IAM views; supports audit and provenance | proposed |
| ADR-004 | Auth | OIDC external IdP, JWT signature+issuer+audience+expiry validation; prefer server-held tokens/BFF if deployment supports it | proposed |
| ADR-005 | Permission | RBAC with organization/project resource checks and deny-by-default; never trust UI permissions | proposed |
| ADR-006 | Analyzer runner | Ephemeral sandbox worker, no privileges/default egress; separate from backend JVM | proposed |
| ADR-007 | Artifact privacy | Encrypted object store, per-tenant isolation, configurable retention and deletion | proposed |
| ADR-008 | Plugin management | Pin versions, validate license/edition, deterministic capabilities and execution evidence | proposed |
| ADR-009 | Model routing | On-demand LLM adapters after static tools; explicit privacy consent and token-cost ceilings | proposed |
| ADR-010 | Reporting | SARIF + PDF with evidence versions and partial coverage, auditable lifecycle | proposed |

## Required acceptance record template
`ADR-ID | decision: accepted/rejected/deferred | owner | date (UTC) | reason | security review | migration/rollback impact`.

## P01-blocking decisions
ADR-001/002/003/004/005/006/007 must be accepted or explicitly deferred with constraints, because they determine public contracts, isolation and storage. ADR-008/009/010 can be scoped for later phases if acceptance criteria preserve security boundaries.

## Operational distinctions
Technical foundations of P00 can pass CI without claiming owner decisions are accepted. P01 starts only after relevant decisions are dispositioned and owner authorizes it.
