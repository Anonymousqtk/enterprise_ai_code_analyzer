# P06 agent handover

Owner tested/accepted P05. P05 PR #6 is open, so `feat/p06-secure-source-ingestion` builds on `feat/p05-organizations-projects` as a stacked branch; main unchanged. Keep P06 PR base on P05 until previous PR merged, then retarget/rebase carefully.

## Implementation
Flyway V5 `source_snapshot`, `source_ingestion_audit`, `source:import` IAM permission. Four input methods: bounded text file, snippet, ZIP validation without extraction, and fixed-host public GitHub immutable commit archives. SHA-256, organization/project FK, QUARANTINED state. Server verifies issuer+subject project-scoped authority, rejects wrong org/project and inactive project. CSRF for OIDC session requests. React New Analysis route at `/#analysis`, no fake findings.

## Scope and safety
Source stored in small PostgreSQL BYTEA for localhost prototype only. No encryption-at-rest, malware scanner, TTL, private repositories, analyzer execution or sandbox. No source to LLM. Don't call this production ready. No P07 source explorer yet.

## Verification
Run `mvn -B -ntp -f backend/pom.xml clean verify` with Docker, `npm ci --prefix frontend`, `npm run --prefix frontend check`, `npm run --prefix frontend test`. See `docs/acceptance/P06.md` and `docs/guides/P06_LOCAL_WINDOWS.md`. Inspect actual GitHub Actions and fix failures before owner review. Never alter P03/P04/P05 data or bypass authorization.

## P06 verification update
P06 technical CI passed at `3b2a9f9`, including PostgreSQL malicious ZIP/permission tests, TypeScript build and Chromium desktop/mobile screenshots. P00-P05 regressions passed on PR. The GitHub fetch needs manual public-network test; production crypto/malware/retention remains unapproved. Owner P06 signoff pending. Draft PR #7 stacked on open P05 PR #6. P07 not started. See docs/acceptance/P06.md.

## P06.1 streaming quarantine upgrade
- Flyway V6 adds optional storage_key, relaxes BYTEA NOT NULL only for new snapshots, raises DB limits to 20 MiB/2,000 entries. Historic source records preserved.
- LocalQuarantineStore stages bounded streams on gitignored disk, SHA-256, then promotes by server UUID; SourceRepository writes metadata+audit. Database failure attempts to remove promoted object.
- SourceGuard validates Path/stream ZIP under 100 MiB expansion and 2,000 entries, with traversal/.git/duplicates rejected. Multipart 20 MiB, request 21 MiB, GitHub fixed-host response stream bounded.
- CI at e8e3eae: backend 44 tests passed, frontend passed; browser outcome in P06 updated Actions. Owner must manually accept >2 MiB ZIP.
- This is deliberately a local disk prototype, not encrypted S3/MinIO or complete crash/orphan/retention/quota protection. Do not declare production secure. P07 not started.
