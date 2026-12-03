# Multi-agent context and token economy

Static-first → indexed symbols/dependencies → relevant snippets → focused LLM → multi-model escalation only for high-severity/high-uncertainty. Do not feed entire repositories into a model. Reuse finding/AST cache only with source and dependency hashes plus scanner/plugin/rule versions and configuration fingerprint.

Proposed context tiers:
- L1 small bounded task: one mini-spec + scoped files + unit tests.
- L2 multi-file feature: spec + plan + scoped architecture/reuse references + acceptance tests.
- L3 security/public API/DB/architecture: full ADR + threat model + validation + owner review.

Prefer deterministic lint, compilation and regression results to repeated model attempts. Retry failure at most twice without new diagnosis. Capture actual usage only where provider API reports it; do not fabricate token counts or claim a universal savings percentage.

Checkpoint at every accepted subtask and before agent switch. Keep a summary of open decisions, next action, source locations, test commands and evidence hashes; do not summarize away critical constraints.
