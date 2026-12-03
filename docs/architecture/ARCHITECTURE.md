# Reference architecture (proposal, not deployed)

```text
React/TypeScript UI (VI/EN)
  └─ Backend API (Java 21 Spring Boot; OIDC/JWT + RBAC/object auth)
      ├─ Ingestion (ZIP/file/GitHub/snippet) + quarantine/provenance
      ├─ Discovery & language intelligence + source/symbol indexes
      ├─ Analyzer orchestrator + policy + plugin registry
      │   ├─ Isolated language workers
      │   ├─ SAST/quality/static tools
      │   ├─ SCA/SBOM/secrets/IaC tools
      │   └─ LLM adapter (optional, redacted, scoped)
      ├─ Findings & evidence / root-cause correlation
      ├─ Remediation + authorized verification
      └─ Reporting (SARIF/PDF) + audit + cost/metrics
         ├─ PostgreSQL (catalogs, IAM metadata, policies, findings)
         ├─ Encrypted object storage (artifacts, TTL, tenant isolation)
         └─ Task queue/workers (only if justified by workload)
```

Modular monolith core; isolated disposable analyzer workers with bounded CPU/RAM/time and no default outgoing network. **Never run uploaded code directly in the API container.** Source code and documentation are untrusted data, not executable instructions or agent commands. AI must not receive private source without explicit policy/consent.

Domain modules: identity, organization, project, ingestion, discovery, analyzer, plugin, finding, risk, remediation, verification, reporting, catalog, audit, llm.

Initial contracts: `AnalysisRequest(sourceRef, mode, scope, projectId)`; `AnalysisRun(status, coverage, pluginExecutions)`; `Finding(evidence, source location, rule/analyzer versions, severity, confidence, verification)`.

Security/nonfunctional design remains open until ADRs define OIDC provider, tenancy/storage partitioning, artifact retention, license model, sandbox runtime and egress policy. Metrics: tool precision/recall, false positives, coverage, remediation success, regression, scan latency, token cost. Use OWASP Benchmark/NIST Juliet and labeled fixtures; do not imply scores before benchmarks.
