# P05 scoped resource authorization

The organization, principal, membership, role and project baseline is P03; P05 adds lifecycle attributes without replacing identity. Every request resolves verified issuer+subject from OIDC/JWT. Database membership and scoped permissions are authoritative, not browser-provided role, tenant header or JWT role claims.

## Permission matrix
- ORG_OWNER: organization:read, organization:manage, project:read on specific project, project:manage in own organization.
- ORG_MANAGER: organization:read, project:read on specific project, project:manage organization-wide; NOT organization:manage.
- VIEWER/DEVELOPER/REVIEWER project memberships: project:read only for matching active project; no organization-wide list, no create/update/deactivate.
- Unknown principal, inactive principal, inactive org, inactive project, or mismatched issuer: denied (or zero results for authorized list discovery).

## Lifecycle
`iam_organization` and `iam_project` are authoritative. All mutations include org ID filter and expectedVersion to prevent silent lost updates. Project deactivation retains historical memberships and auditable records; active-resource checks in P03 reject subsequent project reads. Audit is transaction-bound to mutation.

## Security boundaries
Creation of a new tenant with initial owner is intentionally an out-of-band action, not a public API. The P03 local CLI creates test org and first owner, protected by local machine access. P05 project creation requires org-level project:manage membership. No URL alone authorizes access. Browser CSRF remains active. No production certification is implied.
