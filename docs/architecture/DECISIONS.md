# Architecture Decision Register

| ID | Topic | Default proposal | Status |
|---|---|---|---|
| ADR-001 | Backend | Java 21 Spring Boot modular monolith | proposed |
| ADR-002 | UI | React + TypeScript, accessible design system, VI/EN | proposed |
| ADR-003 | Persistence | PostgreSQL, Flyway, derived DB views | proposed |
| ADR-004 | Authentication | OIDC provider + short-lived validated JWT; BFF session where feasible | requires threat model |
| ADR-005 | Authorization | RBAC authorities + tenant/resource scope, default deny | proposed |
| ADR-006 | Analyzer execution | Ephemeral sandbox workers, no default network/privilege | requires infrastructure review |
| ADR-007 | Artifact lifecycle | Encrypted object storage with configurable retention/deletion | requires policy |
| ADR-008 | Plugin governance | Pinned versions, license/security screening, capability registry | proposed |
| ADR-009 | LLM governance | Provider adapters, consent + minimization, output not trusted evidence | proposed |
| ADR-010 | Report | SARIF + PDF with provenance and partial-scan disclosure | proposed |

No item is implementation-complete merely because it appears in this table.
