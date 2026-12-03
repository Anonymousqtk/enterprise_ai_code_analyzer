package com.enterprise.codeintelligence.modules.workspace.infrastructure;

import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.workspace.api.WorkspaceDtos.*;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class WorkspaceRepository {
    private final JdbcTemplate jdbc;
    public WorkspaceRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}

    public List<OrganizationView> organizations(IdentityKey key) {
        return jdbc.query("""
            select distinct o.id,o.name,o.version from iam_organization o
            join iam_membership m on m.organization_id=o.id and m.active=true
                 and m.project_id is null
            join iam_principal u on u.id=m.principal_id and u.active=true
            join iam_role r on r.id=m.role_id and r.active=true
            join iam_role_permission rp on rp.role_id=r.id
            join iam_permission p on p.id=rp.permission_id
            where o.active=true and u.issuer=? and u.subject=?
              and p.code='organization:read'
            order by o.name,o.id
            """,(rs,n)->new OrganizationView(rs.getObject("id",UUID.class),
                rs.getString("name"),rs.getLong("version")),key.issuer(),key.subject());
    }

    public List<OrganizationView> organization(UUID org) {
        return jdbc.query("""
            select id,name,version from iam_organization where id=? and active=true
            """,(rs,n)->new OrganizationView(rs.getObject("id",UUID.class),
                rs.getString("name"),rs.getLong("version")),org);
    }

    public List<ProjectView> projects(UUID org) {
        return jdbc.query("""
            select id,organization_id,name,description,version from iam_project
            where organization_id=? and active=true order by name,id
            """,(rs,n)->new ProjectView(rs.getObject("id",UUID.class),
                rs.getObject("organization_id",UUID.class),rs.getString("name"),
                rs.getString("description"),rs.getLong("version")),org);
    }

    public List<ProjectView> project(UUID org,UUID id) {
        return jdbc.query("""
            select id,organization_id,name,description,version from iam_project
            where organization_id=? and id=? and active=true
            """,(rs,n)->new ProjectView(rs.getObject("id",UUID.class),
                rs.getObject("organization_id",UUID.class),rs.getString("name"),
                rs.getString("description"),rs.getLong("version")),org,id);
    }

    public int updateOrganization(UUID org,String name,long version) {
        return jdbc.update("""
            update iam_organization set name=?,version=version+1,updated_at=now()
            where id=? and active=true and version=?
            """,name,org,version);
    }

    public UUID createProject(UUID org,String name,String description) {
        UUID id=UUID.randomUUID();
        int changed=jdbc.update("""
            insert into iam_project(id,organization_id,name,description)
            select ?,o.id,?,? from iam_organization o where o.id=? and o.active=true
            """,id,name,description,org);
        return changed==1?id:null;
    }

    public int updateProject(UUID org,UUID id,String name,String description,long version) {
        return jdbc.update("""
            update iam_project set name=?,description=?,version=version+1,updated_at=now()
            where id=? and organization_id=? and active=true and version=?
            """,name,description,id,org,version);
    }

    public int deactivateProject(UUID org,UUID id,long version) {
        return jdbc.update("""
            update iam_project set active=false,version=version+1,updated_at=now()
            where id=? and organization_id=? and active=true and version=?
            """,id,org,version);
    }

    public void audit(UUID org,IdentityKey actor,String action,UUID entity) {
        jdbc.update("""
            insert into workspace_audit(organization_id,actor_issuer,actor_subject,action,entity_id)
            values(?,?,?,?,?)
            """,org,actor.issuer(),actor.subject(),action,entity);
    }
}
