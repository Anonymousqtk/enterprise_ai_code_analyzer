# Anti-garbage / token guard

Forbidden: inventing findings/verification, duplicate code/components, unused abstractions, placeholder production responses, temporary backup files in git, conflicting documents, unapproved dependency changes, hidden test skips, arbitrary API contracts, fake CVE/version, secret/token disclosure, unrestricted tool execution, private-source exfiltration, full-repo copy to LLM, force push and scope drift.

Send only task-relevant context to models. Use static scanners and indexes before LLM, file hashes + dependency impacts for incremental review, deduplicate findings, record actually observed tokens, limit repeated retries, and checkpoint on each accepted unit.

No universal numerical token saving guarantee. Incomplete analyzers and missing build prerequisites must reduce coverage explicitly.
