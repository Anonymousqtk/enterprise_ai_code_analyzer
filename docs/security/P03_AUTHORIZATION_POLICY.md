# P03 authorization policy and threat model

**Authentication (P02) is not authorization (P03).** Verified JWT/OIDC identity resolves to `issuer + subject`; names, email, role strings in JWT, URL params and frontend controls are not authoritative. The IAM DB is the source of truth for grants.

## Policy
- Default deny. The `rbac` profile requires a reachable PostgreSQL connection; if missing, startup fails rather than allowing access.
- Org-level requests require active org, active principal and active org-scoped membership with active role and permission.
- Project-level requests require active project belonging to the selected organization; both org-wide grants (scope null) and matching project-specific grants are considered. A role with project scope alone cannot read org-wide admin data.
- Permission codes are stable technical identifiers. Configurable business catalogs remain P04.
- Only `role:assign` may change membership; current P03 grants only existing predefined roles, to principals provisioned out-of-band.
- Modifying grants writes audit rows in the same transaction. Revocation of last owner blocked; no automatic self-elevation for anonymous/unassigned principal.
- P02 API authentication and CSRF remain active. UI actions never substitute backend checks.

## Operational boundaries
PostgreSQL test instance binds loopback; no admin API publicly bootstraps principals/orgs. Real production identity provisioning, invitation/approval, last-owner concurrent grant conflict, full audit retention policy, tenant-aware background jobs, rate limits and session revocation are pending architecture/security review. P03 is **not production certification**.

## Test matrix
Testcontainers PostgreSQL validates schema and permissions. Test-only JWT principal injection is explicitly isolated in test configuration and not bundled into runtime. Real OIDC end-to-end verification on local Keycloak remains a separate manual acceptance criterion.
