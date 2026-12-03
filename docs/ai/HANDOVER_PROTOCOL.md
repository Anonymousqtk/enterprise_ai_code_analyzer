# AI-independent handover / failover protocol

When one model runs out of tokens or is unavailable, the next model continues **from Git and repository artifacts**, not its own memory.

## Transfer sequence
1. Commit/retain scoped work and write checkpoint in an atomic operation. The state file must identify phase/task/status/completed/pending/approval/nextAction, last branch and commit; dirty files are never silently discarded.
2. Run `python scripts/ai/state.py handover`. Copy its output to the new agent; optionally attach the task specification.
3. New agent reads `AGENTS.md`, constitution, workflow, checkpoint, task, ADRs, relevant source/tests, and runs `python scripts/ai/state.py resume`.
4. On STOP_RECONCILE, **do not** edit until branch and ancestor divergence are resolved. Inspect `git status`, `git log`, `git diff` and user commits; never force-push or reset to match stale state.
5. On READ_SPEC_THEN_RESUME, review dirty paths and actual test results. Continue only pending subtasks inside the accepted scope.
6. Repeat QA, update checkpoint and handover; report files, verification evidence, cost if observable and risks.

## Commands
```bash
python scripts/ai/state.py resume --strict-clean
python scripts/ai/state.py checkpoint --task P00-EXAMPLE --status ready-for-review --next-action "Review tests" --note "Docs validated"
python scripts/ai/state.py handover
```

Writing checkpoint intentionally changes the worktree. If a commit advances Git HEAD after that, ancestry validation permits it. Git SHA records are not security signatures or release approvals; branch mismatch blocks.

## Explicitly excluded
No automatic AI account switching, reading private model billing/token limits, autonomous repository write access, erasure of uncommitted work, or resumption of an unspecified task.
