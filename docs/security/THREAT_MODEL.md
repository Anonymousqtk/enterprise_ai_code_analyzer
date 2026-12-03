# P00 Threat Model — design-time baseline

## Assets and trust boundaries
Assets: uploaded proprietary source, GitHub/OIDC access tokens, analysis findings, SBOM/dependency lockfiles, user roles/tenant IDs, analyzer plugin binaries, risk reports and AI-provider prompts.

Trust boundaries: browser → backend API; API → isolated ingestion storage; orchestrator → untrusted analyzer workers; workers → remote advisory/provider APIs (default-deny); application → IdP/GitHub; organization/tenant → organization/tenant.

## Threat register
| ID | Threat | Prevention design | Verification gate (later phase) |
|---|---|---|---|
| T01 | Zip slip / bomb / symlink traversal | canonical-path validation, entry + decompression caps, file quotas | malicious archive corpus |
| T02 | Malicious build scripts or plugins | disposable sandbox, least privilege, no default network, quotas, immutable worker image | escape/timeout tests |
| T03 | Prompt injection in source/README | source treated as data; restricted AI tools; no execute/email/exfil from code comments | red-team prompt fixtures |
| T04 | Data exfiltration via LLM connector | consent, masking, provider allowlist, org policy, traceable prompts | outgoing traffic controls |
| T05 | Cross-tenant resource access | deny by default, organization+project checks on every route/query/export/job | tenant isolation test matrix |
| T06 | Token theft/forgery/stale role | OIDC token verification, rotation, audience/issuer/expiry checks, scoped sessions | JWT negative tests |
| T07 | CVE false positives or fabricated evidence | resolved versions, trusted advisory ID, tool version, confidence+coverage | labeled benchmark |
| T08 | Supply-chain poisoning of tools | pinned/reviewed versions, license checks, sandbox, provenance | plugin authenticity checks |
| T09 | Resource exhaustion | file/time/CPU/RAM quotas, queues, cancellation | stress test |
| T10 | Unauthorized generated fixes | read-only source default, explicit patch review, separate write scope | reject unauthorized push |
| T11 | SSRF through repo URLs/build dependencies | GitHub host allowlist, private IP blocks, egress allowlist | SSRF tests |
| T12 | Secret leakage via logs/reports | redaction, restricted audit access, retention and encrypted storage | canary secret tests |

P00 does **not** claim these controls are implemented in production. They are binding design constraints and release acceptance criteria for relevant future phases.
