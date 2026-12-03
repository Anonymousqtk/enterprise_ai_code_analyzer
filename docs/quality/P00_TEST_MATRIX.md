# P00 verification / acceptance matrix

| Case | Expected outcome | Test evidence |
|---|---|---|
| R01 All required docs/scripts | Missing file produces non-zero code | `check_repository.py`; unit tests |
| R02 JSON formats/snapshot | Bad version, duplicate IDs, broken evidence paths rejected | `check_repository.py`; Node tests |
| R03 Secret-like tracked file | Gate fails on `.env.prod` or `*.pem` | `test_quality_gate.py` |
| R04 Secret signature | Flag private key marker in code | `test_quality_gate.py` |
| R05 Java / FE hard LOC | Reject oversized applicable files | `quality_gate.py` |
| R06 Agent correct branch + ancestor | Resume allowed with inspection instructions | `test_state.py` |
| R07 Agent switched branch | Resume refuses with STOP_RECONCILE | `test_state.py` |
| R08 Agent divergent HEAD | Resume refuses with STOP_RECONCILE | `test_state.py` |
| R09 Dirty worktree | Report dirty paths; strict mode refuses | `test_state.py` |
| R10 Atomic checkpoint write | No partial checkpoint after successful write | `test_state.py` |
| R11 Dashboard semantic structure | Skip link / main / filter / statuses / command present | `dashboard.test.mjs` |
| R12 Dashboard narrow screens and keyboard | Usable at mobile and desktop widths | Manual browser QA (not automated) |
| R13 CI integration | Python + Node gates pass for pushed SHA | GitHub Actions run URL |
| R14 Owner ADR signoff | Accepted, rejected or deferred with rationale | Manual project owner approval |
| R15 P01 boundary | No product backend/analyzer or production findings claimed | README, snapshot, PR scope |

Future end-to-end work such as ZIP upload, JWT validation or actual security vulnerability detection belongs to P01+ and is **not** an P00 acceptance case.

| R16 | Browser renders hydrated local snapshot at desktop/mobile widths | `scripts/quality/browser_smoke.py` + CI screenshot artifacts |
| R17 | Evidence link cannot traverse outside repository | `test_foundation.py::test_evidence_rejects_repository_escape` |
