# Security and authorization baseline

## IAM
OIDC/OAuth2 identity provider → validate JWT signature/algorithm allowlist/issuer/audience/expiry/nbf/key rotation → resolve user + organization → enforce authority AND object/project/tenant membership server-side. No client-visible role is authorization proof.

Proposed tables only where app owns identity metadata: iam_user, iam_role, iam_permission, iam_user_role, iam_role_permission, iam_organization, iam_membership, iam_project_member, iam_audit_log. Derived `v_iam_user_authority` is not sufficient alone for tenant membership and expiry validation. External IdP owns passwords/refresh tokens unless specifically approved otherwise.

Authorities examples: `project:read`, `source:import`, `review:execute`, `review:read`, `review:approve`, `report:export`, `catalog:manage`, `plugin:manage`, `user:manage`, `role:manage`, `permission:assign`, `audit:read`. Use stable codes, DB-configurable role→authority membership. Role guard in frontend is UX only. Deny by default; 401 vs 403 correctness; audit sensitive operations.

## Threat model
- ZIP bomb/zip-slip/path traversal/symlinks; archive limits, extraction sandbox, content scanning.
- Malicious source builds/tests, build scripts, dependency resolution: no direct run in API, no Docker socket, no privileged mounts, network disabled unless allowlisted, CPU/memory/time limits.
- Secrets/IP: redact, encrypt, tenant-isolate, TTL and consent policies; never copy entire private repo into external model.
- Prompt injection in source, comments, README, GitHub issues or tool output: treat all as data; no command execution or external send from instructions embedded in content.
- Plugin supply chain: signed/pinned packages, license review, sandbox, limited access, watchdog and audit.
- Cross-tenant leakage, insecure direct object references, background task authorization, export/report scope.
- SSRF and GitHub tokens: restrict repository URL/hosts, least privilege, no token logs.
- Generated patches: explain changes and side effects, user approval, separate tests, no push/merge by default.

Security tests must cover escalation, tenant isolation, JWT invalid cases, unsafe archive paths, malicious manifest/build, overlong snippet and plugin failure handling.
