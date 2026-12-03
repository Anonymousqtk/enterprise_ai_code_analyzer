# Product Specification V4.0

## Vision
A **universal code intelligence and risk assessment platform**, not merely a code-review report generator. Provide six answers per substantiated finding: **what is wrong, exact location/evidence, why/root cause, potential impact, remediation recommendation, and verification procedure**.

## Four source inputs
| Input | Required controls | Limits |
|---|---|---|
| ZIP project | size/file limits, zip-bomb and zip-slip protection, malware/secret scanning, sandbox extraction | completeness depends on included manifests/build artifacts |
| One source file | extension + content language detection, optional dependencies | do not imply whole-repo architecture or supply-chain coverage |
| GitHub repository/branch/commit/PR | authorized tokens, scope-limited read access, pinned revision, incremental diff | private repos require explicit consent; no auto write-back |
| Pasted code snippet | bounded content, supported language inference, ephemeral handling | no assured dependency graph, runtime, full auth flow |

## Product review dimensions
Code quality and conventions; architecture and module coupling; business-logic edge cases; security (SAST/authn/authz/crypto/input/data isolation); supply-chain (SBOM, direct/transitive CVEs, EOL, licenses, typosquat risk indicators); performance Java/.NET/Python, SQL, N+1; database modeling; API and contract correctness; reuse/duplication; maintainability; tests; infrastructure/config/IaC; compatibility and upgrades; frontend UI/accessibility.

## Analysis pipeline
1. Secure ingestion and provenance manifest (source hash, revision, consent, scope).
2. Discovery: languages, frameworks, build tools, module and dependency manifests.
3. Language intelligence: parse tree/AST, symbols, imports, dependencies, call and data flow **where supported**.
4. Plugin orchestration: capability + framework + license + prerequisites + runtime policy.
5. Deterministic static analysis, SCA/SBOM, secrets and configuration scans.
6. Targeted AI semantic analysis and *conditional* multi-model review of uncertain/high-risk findings.
7. Finding validation: location, detector/rule version, evidence, severity, confidence, dedup, false-positive state, coverage.
8. Root-cause and impact chain; remediation alternatives with upgrade/breaking-change assessment.
9. Authorized verification: patch diff, targeted tests, rescan, regression, dependency resolution (no automatic merge).
10. Dashboards, audit trail, PDF/SARIF/export, token and plugin metrics.

## Never overclaim
A scan may be partial; a snippet is not a full application. A CVE applies only if identity/version and advisory evidence match; reachability is a separate question. A suggested fix is not verified until the specified checks pass. Tests require a sandbox and permission. AI cannot independently prove business correctness without specification.

## Initial language support
V4.0 core: **Java, C#, Python, JavaScript, TypeScript, SQL**. Prioritize framework-aware plugins; make syntax-only fallback explicit. Later: Go/C/C++/PHP; then Kotlin/Rust/Ruby/Swift; then Scala/Dart/Shell/PowerShell. Every adapter must declare coverage rather than claiming all code is equally supported.

## Findings
Fields: analysisId, sourceArtifactId, sourceHash, language, ruleId, ruleVersion, analyzerId, analyzerVersion, category, severity, confidence, locationPath, startLine/endLine (if available), evidence, causalChain, potentialImpact, recommendation, remediationSteps, acceptanceChecks, verificationStatus, suppressedReason, coverageInfo, status. Immutable original evidence, auditable state transitions.

## Screens (progressively delivered)
Development Control Center; Application Dashboard; Login/User Management; Role Permission Matrix; Catalog Management; New Analysis; Analysis Center; Source Explorer; Architecture Explorer; Code Quality; Security Center; Dependency Explorer; Vulnerability Center; Performance Center; SQL Analysis; Reusability Center; Remediation Center; Verification Center; Plugin Center; Report Center; AI Model & Cost Center; Audit/Monitoring.

## User-facing success
Users can submit an authorized artifact, see exact analyzers run/skipped and coverage, inspect evidence + risk and receive a ranked action plan. After implementing a fix, verified rescans show what remains. No silent patch to external repository.
