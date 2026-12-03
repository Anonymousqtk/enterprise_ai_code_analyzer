# Database, catalogs and query discipline

Business-configurable items (severity labels, languages visible in UI, status labels, rule profiles, priorities, provider types and admin options) belong in normalized `sys_catalog_type` / `sys_catalog_item` and optional translation tables, exposed via `v_sys_catalog`. Store codes and metadata, ordering, active flags, version, created/updated timestamps; unique (type, code) and indexed foreign keys.

View example (design only, actual Flyway migration in later phase):
```sql
CREATE VIEW v_sys_catalog AS
SELECT t.code AS catalog_type, i.id, i.code, i.name,
       i.description, i.sort_order, i.metadata
FROM sys_catalog_type t
JOIN sys_catalog_item i ON i.catalog_type_id = t.id
WHERE t.active = TRUE AND i.active = TRUE;
```

Use parameterized query filtered by catalog_type. A DB view is not source-of-truth storage. Never replace catalogs with hardcoded UNION ALL. Technical authority constants and algorithm identifiers may remain in code. Catalog additions cannot magically enable a parser or analyzer.

All migrations: Flyway, forward-safe, tested rollback plan; no ad-hoc production SQL. Indexes for tenant/artifact queries, constraints and auditing. Avoid `SELECT *`, N+1, SQL injection, unbounded pages; benchmark with plans before asserting speedups. Admin catalog management requires explicit authority.
