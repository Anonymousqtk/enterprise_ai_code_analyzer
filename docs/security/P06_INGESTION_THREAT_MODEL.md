# P06 source ingestion security model

Input sources: local single file, ZIP archive, text snippet and immutable **public GitHub commit**. P06 creates source snapshots only, with QUARANTINED status. No build, execution, archive extraction, LLM transmission, code review or plugin invocation is authorized.

## Authorization
- Every POST verifies external OIDC/JWT issuer + subject using P03 IAM and requires `source:import` on an existing active project within the given organization.
- New `source:import` is assigned to ORG_OWNER, ORG_MANAGER and DEVELOPER at their own organization/project scope. VIEWER and REVIEWER have read permission only where P03 authorizes `project:read`.
- GET returns metadata for the exact authorized project. No raw bytes or cross-org source content download API in P06.
- CSRF protection remains enabled for browser sessions. Roles in tokens or client-side UI are never accepted as authoritative.

## Input guard
- MAX compressed/file/snippet 20 MiB, MAX ZIP decompressed 100 MiB, 2000 ZIP entries.
- Reject zip-slip absolute/traversal/drive/backslash paths, .git directories, duplicate case-insensitive ZIP names, invalid ZIP signature and encrypted archives rejected by Java ZIP reader.
- Validate file name, reject zero bytes and obvious NUL binary payload for files/snippets.
- ZIP is inspected via a bounded streamed disk-backed temporary file for **inspection only, NEVER EXTRACTED OR EXECUTED**. Java ZipInputStream cannot reliably identify Unix symlink metadata; for that reason P06 does **not** unpack or trust any ZIP entry. Future workers must repeat path/symlink checks inside sandbox.
- SHA-256 digest computed on original snapshot bytes; source bytes not returned by list API; provenance stored for GitHub.
- GitHub fetch is public-only, pinned to a full hexadecimal commit SHA, owner/repo normalized. Request host is fixed `api.github.com`; only HTTPS redirect with exact host `codeload.github.com` and matching owner/repo path is accepted. Automatic redirects disabled; no arbitrary URL, no token and bounded streamed bytes. Remote requests have timeouts.
- Source content, filenames and README are untrusted data. No prompt/instructions from source may change agent rules.

## Storage disclaimer (P06 local prototype)
New snapshots are stored as private local quarantine files under `.local/source-quarantine`, with PostgreSQL metadata+project scope+audit. Historic BYTEA snapshots remain in PostgreSQL; migration V6 is additive. This is NOT approved encrypted object storage, quarantine malware scanning, retention enforcement or production isolation. Before production: replace with encrypted tenant-scoped object storage, TTL/deletion pipeline, content scanning, size/quota limits and malware-specific tests. Do not ingest sensitive/private source into this dev environment.

## Not proved by tests
CI can validate ZIP guards and IAM scope using Testcontainers; it cannot prove GitHub network availability or encrypted at-rest production guarantees. Chromium smoke only checks anonymous UI rendering; owner must test actual authenticated uploads.
