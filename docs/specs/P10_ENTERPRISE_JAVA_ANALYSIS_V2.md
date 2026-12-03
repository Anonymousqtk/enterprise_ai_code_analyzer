# P10 — Enterprise Java Code Analysis V2 (Decision / implementation contract)

**Status 2026-12-03:** architecture accepted as target, NOT implemented end-to-end.
**Scope:** P10 only. P11 C# remains blocked until P10 technical and owner acceptance.
**Non-goal:** Claiming that “all standards / all vulnerabilities / 100% secure” can be automated.

## 1. Problem statement / current truth

Today, P10 uses `JavaAstScanner` (JavaParser, `p10-ast-1.0`), five
LOW-confidence AST *signals*, a project-scoped immutable P09 policy, a
P07-indexed snapshot, SHA-256 checking, file/rule manifest V11 and AST skip
status V12. Finding only unused imports in a real project is entirely plausible.
**Even 5/5 EXECUTED + VERIFIED_LIMITED currently means only these five rules
were invoked.** No semantic resolution, whole-program taint, bytecode analysis,
dependency advisory scan or high-fidelity performance / SQL review runs today.

## 2. Target architecture

```text
P06 sealed snapshot + P07 index + P09 immutable Policy revision
                         │
                 P10 Scan Orchestrator
           preflight: language/build/toolchain/permissions
                         │
                Isolated scan workers
       ┌─────────────────┼─────────────────┐
       │ Source-only      │ Build-aware      │ Security/dataflow
       │ JavaParser       │ SpotBugs + FSB   │ CodeQL or approved Semgrep
       │ PMD              │ optional Error   │ + targeted rules
       │ Checkstyle       │ Prone             │
       └─────────────────┼─────────────────┘
                         │
            Normalized evidence / SARIF 2.1.0
           fingerprint, confidence, location, engine
                         │
      Dedupe + correlations + policy + quality gate
                         │
   Dashboard: Findings / Risk / Coverage / Blockers / Fixes
                         │
            Human review and safe patch preview
```

**Isolation is mandatory.** Never compile, execute build scripts, load classes
or run third-party analyzers in the Spring Boot API JVM. Worker image pins,
offline/no outbound by default, resource quotas, PID limits, read-only rootfs,
no source-to-host mounts or secrets and bounded output/timeouts. Maven/Gradle
plugins are *executable code* and therefore require explicit opt-in and a
separately hardened build-worker workflow. Never auto-fetch dependencies or
silently grant network. If a required classpath cannot be built safely, mark
the engine BLOCKED_NO_CLASSPATH (do not pretend typed/bytecode rules passed).

## 3. Standards / traceability

- **CWE** is the primary normalized weakness taxonomy; map findings to a
  specific CWE only where the rule truly supports that mapping.
- **OWASP ASVS 5.0.0** is a requirements baseline; many controls require
  configuration, architecture, dynamic tests and manual verification.
  Never claim “ASVS passed” solely from static code.
- **OWASP Top 10 / API Security Top 10** provide risk categories; not
  individual machine-verifiable rules by default.
- **SEI CERT Oracle Java** and Oracle Secure Coding Guidelines define
  coding practice checks; rule applicability depends on Java version.
- **NIST SP 800-218 SSDF** frames software-development governance;
  scanner output is evidence for selected practices, not an SSDF certificate.
- **SARIF 2.1.0** is output interchange format; retain engine-native
  result/provenance and normalize without discarding original source.
- **CycloneDX** for SBOM and vulnerable dependencies, with the dependency
  correlation *owned by P15*. P10 only defines consumption/links, not P15
  implementation.

Official references:
https://asvs.owasp.org/ ; https://cwe.mitre.org/ ;
https://cmu-sei.github.io/secure-coding-standards/sei-cert-oracle-coding-standard-for-java/ ;
https://www.oracle.com/java/technologies/javase/seccodeguide.html ;
https://csrc.nist.gov/pubs/sp/800/218/final ;
https://www.oasis-open.org/standard/sarif-v2-1-0/ ;
https://cyclonedx.org/specification/overview/

## 4. Java rule domains

| Domain | Expected deep checks | Preferred evidence / engines |
|---|---|---|
| Correctness / reliability | null dereference, equals/hashCode, unreachable/dead logic, bad exception behavior, resource ownership | PMD + SpotBugs + selective AST |
| Java concurrency | unsafe publication, locks, mutable shared state, atomicity, data races (static approximations) | SpotBugs, CodeQL, custom context review |
| Security / taint | SQL/HQL/OS command/template/LDAP/XPath injection, XSS, XXE, SSRF, path traversal, deserialization | CodeQL/Semgrep taint + Find Security Bugs, with source-to-sink traces |
| Authentication / access control | missing method/endpoint authorization, insecure role checks, IDOR *signals*, insecure defaults | Spring-aware patterns + application context + manual validation |
| Cryptography / secrets | weak crypto, hardcoded secrets, insecure PRNG, unsafe TLS, key handling | Find Security Bugs + CodeQL + targeted secrets scanner |
| SQL/JPA | SQL concatenation, N+1 suspects, unbounded fetching, loop query, transaction misuse, lack of pagination | AST/call graph/JPA-aware analysis; query plans require DB evidence |
| Performance | repeated costly operations, boxing, allocations in loops, expensive regex, connection pool misuse | PMD/SpotBugs/AST + optional profiling (not claimed from static alone) |
| Architecture | controller-service-repository layer boundaries, circular dependencies, cohesion/coupling, duplicated logic | package dependency graph + ArchUnit style checks + project rules |
| Quality / maintainability | cyclomatic/cognitive complexity, giant methods/classes, too many dependencies, duplication | PMD/Sonar/AST; tokenize and fingerprint duplication |
| Coding convention | naming, formatting, imports, Javadoc, ordering, source layout | Checkstyle (separate low-priority quality channel) |
| Dependency / supply chain | CVE, vulnerable transitive libs, licenses, SBOM, stale versions | P15 (Dependency-Check, CycloneDX, advisory), linked not misrepresented as P10 |
| Safe remediation | preview exact patch, recipe ID, tests after patch, owner approval | OpenRewrite; no silent source rewrite |

## 5. Mode selection (not universal 'run everything')

- **Fast / PR**: only changed Java paths + affected dependents; targeted
  AST, PMD and Checkstyle; bounded minutes; baseline-aware new findings.
- **Deep / Project**: all indexed Java, build-aware SpotBugs/FSB where
  permitted, full PMD rules, CodeQL/Semgrep where licensed/available,
  cross-file / call-graph checks, correlation.
- **Security / Release**: Deep + expanded security queries, cross-module
  dependencies and linked P15 supply chain results; manual hotspots review.
- **Custom**: policy selects explicit engines/rules, scope, thresholds,
  exclusions, trusted generated/test code and per-project compliance mapping.

All modes record which engines were requested, eligible, started, completed,
skipped, blocked, timed out and failed. Missing capability is visible as GAP.

## 6. Evidence contract (required new schema)

Each engine execution:
`engineId,engineVersion,imageDigest,toolchain,mode,status,start,end,timeout,
exitCode,policyRevision,snapshotSha,classpathState,filesExpected,filesScanned,
filesFailed,ruleIdsRequested,ruleIdsExecuted,ruleIdsUnsupported,artifactHash`.

Each finding:
`runId,engineId,originalRuleId,normalizedRuleId,ruleVersion,domain,
CWE?,ASVS?,severity,confidence,path,startLine,endLine,reason,
evidenceKind,trace[],symbol?,fingerprint,sourceHash,
suppressionState,triageState,remediationRef?`.
No full secret literal, credential value, unredacted source snippet or prompt
content should be persisted. Taint traces must be bounded, reviewed, and
redacted.

Coverage is a **matrix of engine × file × rule × semantic prerequisite**,
not just “40/40 Java” and “5/5 enabled”. Blocked, unsupported, unparseable,
not-selected, not-run and partial must never count as a deep scan pass.

## 7. Correlation and quality gates

- Normalize results to SARIF 2.1.0, preserve raw report hash and tool version.
- De-duplicate identical causes across tools using stable file/line/rule/
  trace fingerprints, preserving independent tool attestations.
- Separate confirmed / high-confidence findings, heuristic signals,
  security hotspots (require review) and absent-evidence blockers.
- Policy budgets for new critical/high findings; no hard gate on arbitrary
  project-wide legacy findings by default; owner can tune thresholds.
- Rule-specific positive AND negative gold fixtures; precision/recall measured
  per rule against curated annotations, not guessed.
- Differential verification: scan same snapshot/policy twice (determinism),
  evaluate cross-file / test fixtures, security negative cases, timeouts,
  malformed ZIP/Java, multi-tenancy and rollback.
- Report per-engine *actual* status; never fabricate an all-green project
  score from partial detection.

## 8. P10 implementation slices / blocking criteria

| Slice | Output | Verification |
|---|---|---|
| P10.2-A | Engine registry + per-engine capability/availability audit + policy mapping; no false executed rules | Unit+DB/API tests for disabled/unavailable/blocked |
| P10.2-B | Hardened source-only worker + PMD and Checkstyle adapters | Native machine-readable reports, line mapping, timeout & sandbox tests |
| P10.2-C | Opt-in isolated build context + SpotBugs + Find Security Bugs adapter | Bytecode tests, no-build blocked coverage, security isolation |
| P10.2-D | CodeQL and/or Semgrep taint engine + source/sink/trace evidence | Multi-method injection fixtures, dependency/classpath preflight |
| P10.2-E | Cross-engine SARIF store, dedupe, CWE/ASVS rule mapping, explainability | Exact per-engine provenance, preservation and duplicate test |
| P10.2-F | Spring/JPA/performance + architecture reviews with guarded confidence | Regression corpus for N+1, @Transactional, authorization |
| P10.3 | 2D/3D coverage matrix, failure status, P06/P07 checksum and history | No false green if a worker is unavailable |
| P10.4 | UX findings by priority, trace flow, filtered results, owner action plan | Real authenticated desktop/mobile project |
| P10.5 | Security hardening, performance benchmark, regressions, owner gate | Owner signs off P10; only then P11 may begin |

**Current outcome:** only the JavaParser AST part of P10.1 exists. This document
is a design specification, not a claim that the listed engines execute today.
