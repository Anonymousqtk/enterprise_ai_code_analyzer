# P04: Organization-scoped database catalogs

## Purpose
Runtime-editable business lists (languages, framework names, file category labels, status display options) belong in PostgreSQL. Technical constants for control flow and executable analyzer languages remain in source. Adding a catalog value alone does **not** install or enable an analyzer plugin.

## Schema and view
Flyway `V3__catalog_management.sql` introduces:
- `sys_catalog_type`: UUID, organization UUID, immutable code, display name, description, active flag.
- `sys_catalog_item`: UUID, organization UUID, FK to catalog type in same organization, immutable item code, name, description, sort_order, metadata JSONB object, active flag, version.
- `v_sys_catalog`: read-only view showing only active types and items, includes organization/type fields and item version.
- `sys_catalog_audit`: append-only mutation log with issuer+subject, scope, action and entity.

Unique constraints enforce organization+type code and type+item code. The composite FK prevents an item from linking to another organization's type. Sorting is deterministic: sort_order, then code.

## Authorization and concurrency
- `catalog:read` for ORG_OWNER/ORG_MANAGER on active org-level membership.
- `catalog:manage` for ORG_OWNER on active org-level membership. Backend evaluates issuer+subject and org in PostgreSQL, never frontend role claims.
- POST, PUT and DELETE require CSRF when using a browser session. No public catalog modification.
- PUT and DELETE compare `expectedVersion` to database `version`, increment on success, return HTTP 409 for stale versions.
- DELETE is soft-deactivation; actual rows retained for referential integrity. Catalog type deactivation API and historical-data recovery are not in P04.
- Type codes and item codes are immutable. Technical identifiers are uppercase underscore codes; this avoids accidental breaking changes to consumers.
- Changes are audited in the same transaction as data modifications.

## REST interface
`/api/v1/organizations/{orgId}/catalogs`

| Method | Path | Permission | Purpose |
|---|---|---|---|
| GET | `/types` | catalog:read | Active types |
| POST | `/types` | catalog:manage | New type |
| GET | `/{typeCode}/items` | catalog:read | Active values for type |
| POST | `/{typeCode}/items` | catalog:manage | New value |
| PUT | `/{typeCode}/items/{itemId}` | catalog:manage | Update name/metadata/order with expectedVersion |
| DELETE | `/{typeCode}/items/{itemId}?expectedVersion=N` | catalog:manage | Soft-deactivate with optimistic version |

## Integration restrictions
- Views are query interfaces, not storage.
- JSONB metadata must be a JSON object and is size-limited in application validation.
- DB role/permission catalog remains a technical authorization schema, not mutable through P04 catalog APIs.
- No generic SQL execution, no arbitrary script/plugin execution, no arbitrary catalog renaming.
- Future P05/P06 modules should use a shared catalog select component and controlled catalog API, without copying static options into their pages.
