# P00 quality gate: enforced now vs specified for future phases

## Executable in P00
- `python scripts/quality/check_repository.py`: required artifacts, JSON schema versions, unique snapshot IDs, dashboard links, DOM IDs and no false product-implementation claim.
- `python scripts/quality/quality_gate.py`: tracked secret-like filenames, selected secret signatures in code, unsupported symlinked code, applicable frontend/backend logical-line caps. **Not comprehensive SAST.**
- `python -m unittest discover -s tests -p "test_*.py" -v`: checkpoint branch mismatch, non-ancestor protection, atomic write, dirty-worktree detection, source hygiene contract, repository docs.
- `node --test tests/dashboard.test.mjs`: P00 dashboard snapshot and accessibility static contract.
- `python scripts/ai/state.py resume`: successful transfer precondition, correct branch and ancestor. Does not reset or write.
- GitHub Actions runs the above on feature branch and PR.

## Manual P00 checks
1. From repo root run `python -m http.server 8000`, open `http://localhost:8000/p00/`.
2. Test desktop/narrow viewport, filter All/Implemented/Approval, keyboard skip link, Copy fallback, and readable statuses.
3. Disable network: UI should still work with system-font fallback, except copy may need secure context.
4. Verify PR diff only changes P00 files and `main` is untouched.
5. Review open decisions and explicitly approve/reject/defer, then update ADR status and checkpoint.

## Future gates, NOT enforced by P00
Backend actual compile/Spotless/Checkstyle/PMD CPD/SpotBugs/ArchUnit/JaCoCo; frontend React strict TS/ESLint/Prettier/Storybook/Vitest/Playwright/axe; Java/SQL security and dependency scanners, malware checks, secrets comprehensive, worker sandbox isolation, tenant authorization, coverage benchmark and evidence-based findings. Add tests at first source implementation and enforce via CI at corresponding phase. Do not label these future gates as passing now.

## Quality thresholds (proposals, not measurements)
Hard file-size caps from `.ai/rules/CODE_LIMITS.json`; target ≥80% coverage of newly introduced testable business code, duplication ≤3% new code, WCAG 2.2 AA and performance/accessibility benchmarks in controlled environment. Values may be ratified in ADR; no fake baseline measurements.

## Completion rule
A zero exit code from P00 CI validates **P00-only artifacts**. It does not establish a production secure or functional code analyzer. Any known blocker must be noted in handover.

## Real browser CI smoke

Chrome/Chromium headless renders the static dashboard at desktop 1440×900 and mobile 390×844, verifying fetched snapshot values are present in the hydrated DOM and writing screenshots as CI artifacts. This covers rendering and loading only; it does not constitute manual accessibility review, keyboard interaction testing, visual regression comparison, penetration testing or WCAG certification.
