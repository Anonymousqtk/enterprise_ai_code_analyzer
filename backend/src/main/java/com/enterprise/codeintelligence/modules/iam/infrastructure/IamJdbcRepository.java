package com.enterprise.codeintelligence.modules.iam.infrastructure;

import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class IamJdbcRepository {
    private final JdbcTemplate jdbc;

    public IamJdbcRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean projectExists(UUID org, UUID project) {
        Boolean found = jdbc.queryForObject("""
            select exists(select 1 from iam_project
              where id = ? and organization_id = ? and active = true)
            """, Boolean.class, project, org);
        return Boolean.TRUE.equals(found);
    }

    public boolean hasPermission(IdentityKey principal, UUID org, UUID project, String permission) {
        String sql = """
            select exists(
              select 1 from iam_principal u
                join iam_membership m on m.principal_id = u.id
                join iam_organization o on o.id=m.organization_id
                join iam_role r on r.id=m.role_id
                join iam_role_permission rp on rp.role_id=r.id
                join iam_permission p on p.id=rp.permission_id
              where u.issuer=? and u.subject=? and u.active=true
                and m.organization_id=? and m.active=true and o.active=true
                and r.active=true and p.code=?
                and (m.project_id is null or m.project_id=?)
            )
            """;
        // Org-level requests require a matching org-level membership, never project-scoped.
        if (project == null) {
            sql = sql.replace("and (m.project_id is null or m.project_id=?)",
                    "and m.project_id is null");
            return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class,
                    principal.issuer(), principal.subject(), org, permission));
        }
        if (!projectExists(org, project)) {
            return false;
        }
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class,
                principal.issuer(), principal.subject(), org, permission, project));
    }

    public List<RolePermission> matrix() {
        return jdbc.query("""
            select role_code,role_name,permission_code
            from v_iam_role_permission_matrix order by role_code,permission_code
            """, (rs, row) -> new RolePermission(
                rs.getString("role_code"), rs.getString("role_name"),
                rs.getString("permission_code")));
    }

    public List<MembershipView> memberships(UUID org) {
        return jdbc.query("""
            select m.id, u.issuer,u.subject,r.code as role_code,m.project_id
            from iam_membership m
            join iam_principal u on u.id=m.principal_id
            join iam_role r on r.id=m.role_id
            where m.organization_id=? and m.active=true
            order by u.subject,r.code
            """, (rs, row) -> new MembershipView(
                rs.getLong("id"),rs.getString("issuer"),rs.getString("subject"),
                rs.getString("role_code"),rs.getObject("project_id", UUID.class)), org);
    }

    public boolean roleExists(String roleCode) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists(select 1 from iam_role where code=? and active=true)",
                Boolean.class, roleCode));
    }

    public long upsertMembership(UUID org, IdentityKey subject, UUID project, String roleCode) {
        // The principal must be provisioned by a trusted administrator outside the request.
        List<Long> users = jdbc.query("""
            select id from iam_principal where issuer=? and subject=? and active=true
            """, (rs, n) -> rs.getLong(1), subject.issuer(), subject.subject());
        if (users.isEmpty()) {
            throw new IllegalArgumentException("Principal has not been provisioned");
        }
        if (project != null && !projectExists(org, project)) {
            throw new IllegalArgumentException("Project is not in the organization");
        }
        Long role = jdbc.queryForObject(
                "select id from iam_role where code=? and active=true", Long.class, roleCode);
        List<Long> existing = jdbc.query("""
            select id from iam_membership where principal_id=? and organization_id=?
              and project_id is not distinct from ? and role_id=?
            """, (rs,n) -> rs.getLong(1), users.getFirst(), org, project, role);
        if (!existing.isEmpty()) {
            jdbc.update("update iam_membership set active=true where id=?", existing.getFirst());
            return existing.getFirst();
        }
        return jdbc.queryForObject("""
            insert into iam_membership(principal_id,organization_id,project_id,role_id)
            values (?,?,?,?) returning id
            """, Long.class, users.getFirst(),org,project,role);
    }

    public int revokeMembership(UUID org, long membershipId) {
        // Prevent locking out the organization by removing the only active owner.
        List<Boolean> orgOwners = jdbc.query("""
            select (r.code='ORG_OWNER' and m.project_id is null) as owner_scope
            from iam_membership m join iam_role r on r.id=m.role_id
            where m.id=? and m.organization_id=? and m.active=true
            """, (rs,n) -> rs.getBoolean("owner_scope"), membershipId, org);
        if (orgOwners.isEmpty()) {
            return 0;
        }
        if (Boolean.TRUE.equals(orgOwners.getFirst())) {
            Integer owners = jdbc.queryForObject("""
                select count(*) from iam_membership m
                join iam_role r on r.id=m.role_id
                join iam_principal u on u.id=m.principal_id
                where m.organization_id=? and m.project_id is null and m.active=true
                  and r.code='ORG_OWNER' and r.active=true and u.active=true
                """, Integer.class,org);
            if (owners != null && owners <= 1) {
                throw new IllegalStateException("Cannot revoke the last organization owner");
            }
        }
        return jdbc.update("update iam_membership set active=false where id=? and organization_id=?",
                membershipId,org);
    }

    public record RolePermission(String roleCode, String roleName, String permissionCode) {}
    public record MembershipView(long id, String issuer, String subject, String roleCode, UUID projectId) {}
}
