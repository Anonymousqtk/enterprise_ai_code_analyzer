# P00 ADR review packet — recommendation, not approval

This packet is meant to make owner signoff concise and informed. These options were selected as a proposed engineering baseline; **no owner approval is implied**. Record decisions in `docs/architecture/DECISIONS.md`.

| ID | Recommended decision | Reason | Guardrail / unresolved parameter |
|---|---|---|---|
| ADR-001 | Java 21 Spring Boot modular monolith; analyzer workers separate | Cohesive IAM/finding/business contracts before microservice overhead | Choose build tool Maven/Gradle; worker SDK compatibility |
| ADR-002 | React + TypeScript strict, Vite, design-system reusable components | Strong analyzer dashboard ecosystem, VI/EN, maintainability | Select exact supported versions, accessibility policy |
| ADR-003 | PostgreSQL + Flyway; controlled object storage for source artifacts | Audit, catalogs, findings and versioned migration | Choose hosting, RPO/RTO, migration rollback |
| ADR-004 | OIDC authorization-code+PKCE with trusted provider; prefer BFF/HttpOnly server session | Minimizes browser token exposure; avoids custom credential handling | Choose IdP, redirect origins, CSRF, cookie domains, JWT/audience validation |
| ADR-005 | Deny-by-default RBAC + organization/project scope check | Prevents tenant leakage and role escalation | Define exact resources, grants, revocation SLA and service actor policy |
| ADR-006 | Disposable isolated workers without privileged mounts or default egress | Untrusted ZIP/build scripts can execute malicious code | Choose sandbox/container isolation, images, budgets and egress gates |
| ADR-007 | Encrypt artifacts and findings at rest, tenant scoping and configurable TTL | Private source/IP and GDPR-like deletion concerns | **Owner must choose** retention windows, region, deletion and key rotation |
| ADR-008 | Pin specialized analyzers by language and license; do not activate by mere config | Tool versions, licenses and bytecode prerequisites vary | Evaluate CodeQL/commercial plugins and latest support matrix |
| ADR-009 | Deterministic tools before optional approved-model requests | Limits hallucinations, source sharing and token cost | LLM providers, DPA, opt-in and data minimization |
| ADR-010 | SARIF + PDF with exact source/provenance and partial coverage | Machine and human reports without invented assurance | Release format, signing, export tenant policy |

## Decisions owner must supply before implementation
Identity provider, cloud/on-prem hosting, private-source retention/deletion periods, organization boundaries, tool licensing/budget and LLM data policy. An engineering recommendation cannot decide legal/privacy/business requirements.

## Approval record
For each ID: `accepted | rejected | deferred` with owner, UTC date, rationale, constraints and related security threat. Deferred security boundaries must include a mitigation (for example, P01 cannot ingest untrusted code until sandbox is implemented).

## P00 closeout
GitHub CI success proves repository/tests only. Browser smoke proves UI rendering in Chrome only; not WCAG AA, full usability or security. Owner acceptance is separate. P01 remains blocked until approval.
