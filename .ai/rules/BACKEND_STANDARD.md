# Backend standard (proposed)

Java 21, Spring Boot, Gradle or Maven decision in ADR. Modular monolith first:
`modules/<domain>/{api,application,domain,infrastructure}`.

- Controller only validates, maps requests and delegates; service/use-case owns orchestration; domain owns business rules.
- Constructor injection; no circular dependencies, entity exposure, business logic in controller or unchecked blanket exceptions.
- DTO validation; parameterized SQL; paginated bounded queries; index/EXPLAIN evidence for optimization.
- Transaction boundaries explicit; idempotency and concurrency tested; log correlation IDs, never tokens or source secrets.
- OIDC/JWT validation through maintained libraries; method and object-level permission checks.
- Shared utilities only for verified cross-feature use; no `CommonUtils` dump.
- Technical thresholds: Controller warn 120/hard 200 lines; Service 200/300; Repo 100/200; Entity 150/250; DTO 80/150; Mapper 100/200; Utility 150/250; Test 300/500; method warn 25/hard 50 lines; cyclomatic warn 8/hard 12. Count logical source lines excluding blank-only/comment-only lines; refactor semantically, not by hiding code.
- Proposed gates: formatting, Checkstyle, PMD/CPD, SpotBugs, ArchUnit, JUnit, JaCoCo, dependency/secret scans, and build. Gate integration occurs in later phases.
