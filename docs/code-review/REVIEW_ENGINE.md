# Evidence-driven analysis, not report-only review

## Modes
Quick, Standard, Deep, Security, Performance, Enterprise Full. Scopes: snippet, file, module, project, diff/PR, incremental or authorized scheduled scan.

## Detectors and evidence
Use static analyzers first; organize rules by language, framework, version and data available. Normalize result to finding schema with source hashes and detector versions. Correlate across tool outputs; deduplicate by stable key (rule family, location, sink/source, cause). Do not assume all similar text is duplicate.

For AI-inferred issues label **hypothesis / needs validation**, cite actual source and reason. Business logic requires relevant product spec/expected behavior. Severity × exploitability/likelihood × asset impact × exposure, with verified critical risks taking priority. Avoid misleading single-number quality scores; if dimensions are N/A, explain exclusions and weight normalization.

## Remediation
For vulnerable transitive dependencies: identify lockfile-resolved version and advisory, trace dependency path (direct → transitive), evaluate reachability if possible, compare supported upgrades or alternative dependency, enumerate breaking changes and mitigations, define regression/build/rescan checks. A suggested patch is not closed until verified.

## Tooling security
Scanned repository is read-only by default. No generated code pushed to source repo without explicit separate authorization. Agent-generated fixes require diff review and applicable tests.

## Output
Risk Dashboard, Code Quality, Architecture, Security, Dependency and Vulnerability, SQL/Performance, Reuse, Remediation/Verification, Reporting + SARIF. Each visualization must distinguish confirmed, suspected, unavailable and not assessed.
