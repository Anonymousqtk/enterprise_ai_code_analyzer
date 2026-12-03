# P00 handover (canonical task context)

Branch: `feat/v4-enterprise-foundation`. PR: https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/pull/1

## Delivered in P00
Lean SDD governance, product/architecture/security/database/plugin/review specifications, coding/reuse/complexity policies, quality tests, CI workflow, cross-agent state CLI and **read-only Development Control Center** at `p00/index.html`.

## New agent must do
1. Read AGENTS.md, .ai/constitution.md, .ai/rules/WORKFLOW.md and .ai/state/CHECKPOINT.json.
2. Run `python scripts/ai/state.py resume`. Check branch, HEAD ancestry and dirty files. STOP on divergence.
3. Review actual file diff and `docs/acceptance/P00.md` / `docs/architecture/DECISIONS.md`.
4. Run `python scripts/quality/check_repository.py`, `python scripts/quality/quality_gate.py`, Python and Node unit tests; report evidence honestly.
5. **Do not begin P01** without completing P00 gates and obtaining needed owner approval.

Open: choose OIDC and JWT strategy, worker isolation/host, storage retention/tenant model, licensing, hosting/cost. Do not invent approvals. The P00 UI is a local snapshot, not a running production backend or analyzer.
