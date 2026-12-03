# Workflow: Lean SDD + cross-agent continuity

1. **Resume**: read AGENTS, constitution, checkpoint, pending ADRs; inspect branch, diff, target files and prior evidence.
2. **Specify**: one task with outcome, scope, constraints, acceptance, security and UI impact.
3. **Discover**: inspect existing modules, dependencies, symbols, UI components and language plugins.
4. **Plan**: smallest change, test strategy, decisions. Obtain approval for schema/JWT/RBAC/dependency/public contract.
5. **Implement**: only scoped files, no silent dependency upgrade, no hardcoded mutable catalogs.
6. **Validate**: formatting, build, static analysis, tests, security, accessibility where applicable.
7. **Review**: compare diff with spec; duplicate/reuse review, authorization/tenant boundary and false-positive review.
8. **Converge**: checkpoint, handover, actual evidence and token measurements if available. Stop at accepted scope.

## Agent transfer
An incoming agent must **not** blindly continue a chat transcript. Check git status, head commit and checkpoint; if divergent, stop and reconcile rather than reset/force-push.

A failure is a finding, not permission to downgrade a rule. Max two repeated attempts without a new hypothesis; capture evidence and escalate.
