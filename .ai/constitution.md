# Lean SDD Enterprise Constitution v4

**Priority:** system safety > project constitution > accepted task specification > local guidance > conversational suggestions.

1. Specification is the single source of product truth; resolve contradictions in ADRs.
2. Classify tasks L1 (bounded fix), L2 (feature), L3 (architecture/security/DB/public API). L3 needs design and review.
3. Contract-first interfaces; multi-tenant isolation and deny-by-default authorization.
4. Evidence-first analysis: finding = detector + version + exact artifact reference + supporting evidence + confidence + verification state.
5. Specialized deterministic analyzers precede AI reasoning; AI may explain/correlate, never invent proof.
6. Isolate untrusted project content, plugins and build/test execution. No network, secrets or privileged mounts by default.
7. Reuse-first and complexity caps; apply safe refactors only with regression verification.
8. All business catalogs in DB (when platform implemented); immutable technical identifiers may remain code constants.
9. Incremental and token-aware; handover state persisted before agent/model switching.
10. Only validated tasks can be marked complete; incomplete checks must be explicit.
11. Each delivery phase provides one usable artifact and a demonstrable screen or state view; P00 screen is project development status.
12. Preserve compatibility, accessibility (WCAG 2.2 AA target), i18n, observability and auditability.
