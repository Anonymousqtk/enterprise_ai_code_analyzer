# Analyzer plugin strategy and contract

## Distinct concepts
**Analyzer Plugin** executes language/tool-specific deterministic checks. **AI Skill** instructs agent behavior/UI design. **MCP Connector** integrates authorized external services. They are not interchangeable.

## Capability and tool candidates (verify edition/license before enabling)
| Area | Candidates |
|---|---|
| Java | Checkstyle, PMD/CPD, SpotBugs + FindSecBugs, JavaParser, ArchUnit, CodeQL |
| C# | Roslyn Analyzers, StyleCop, CodeQL, Semgrep; NDepend where licensed |
| Python | Ruff, Pylint, Bandit, mypy/Pyright, Semgrep |
| JS/TS | ESLint, TypeScript compiler, Semgrep, CodeQL, Babel/TS AST, Knip |
| React | React ESLint rules, axe-core and performance profilers in controlled runtime |
| Go | Staticcheck, golangci-lint, gosec |
| C/C++ | clang-tidy, Clang Static Analyzer, Cppcheck, CodeQL, sanitizers |
| Rust | Clippy, cargo-audit; other tools only when platform support verified |
| PHP | PHPStan, Psalm, PHP_CodeSniffer |
| Ruby | RuboCop, Brakeman |
| Kotlin | detekt, ktlint |
| Swift | SwiftLint, SwiftSyntax |
| SQL | SQLFluff, SQLGlot, database-specific EXPLAIN in authorized environment |
| Shell/IaC | ShellCheck, Hadolint, Semgrep, Trivy |
| Supply chain | OSV-Scanner, Trivy, Syft, Grype, OWASP Dependency-Check, Gitleaks, OpenSSF Scorecard, Renovate (approval), Cosign |

Selection must be capability-aware and scoped. For example SpotBugs requires compiled bytecode; without it mark unavailable/partial. No analyzer can guarantee every language issue or business-logic flaw.

## Manifest
```json
{
  "id": "java-spotbugs",
  "version": "PINNED-VERSION",
  "kind": "STATIC_ANALYZER",
  "languages": ["java"],
  "capabilities": ["BUG_DETECTION", "SECURITY"],
  "requires": ["bytecode"],
  "sandbox": {"network": false, "timeoutSeconds": 300},
  "output": "UNIFIED_FINDING",
  "enabled": false,
  "licenseApproved": false
}
```

Plugin contract: `metadata()`, `supports(context)`, `analyze(request)`, `healthCheck()`. Each emits execution metadata (status OK/PARTIAL/SKIPPED/FAILED), tool version, inputs hash, coverage, warnings, elapsed, findings with source coordinates and raw evidence reference. Never silently transform failed into passed.

Proposed evaluation weights: precision 25, detection coverage 20, language/framework fit 15, evidence quality 10, performance 10, update/security posture 10, license/cost 5, integration 5. Benchmark and reweight based on actual workloads. No tools are installed by this P00 commit.
