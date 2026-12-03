# Reuse-first & safe refactoring

Search symbols, registry, API schemas, package/module boundaries, hooks, components, validators, tests and DB views before creating a function or file. Evaluate semantic equivalence: inputs, outputs, errors, side effects, tenant/authority context and performance.

Decision order: reuse as-is → configure parameters/props → compose existing parts → extend cohesive abstraction → extract shared module when cross-feature reuse is demonstrated → create a new component with explanation.

Refactor pipeline: detect → inspect dependencies/tests → choose boundary → implement minimally → run regression → document evidence.

Allowed automatically with checks: formatting, safe import cleanup, verified private extraction. Requires approval: API/DB schema change, shared abstraction across modules, security logic, framework/dependency migration, public contract, authorization rules, production auto-fix or GitHub push into scanned repos.
Never split solely to satisfy line count or create needless indirection.
