package com.enterprise.codeintelligence.modules.policy.infrastructure;

import com.enterprise.codeintelligence.modules.policy.api.PolicyDtos.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class PolicyRepository {
    private final JdbcTemplate jdbc;
    public PolicyRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public List<RuleView> rules() {
        return jdbc.query("""
            select code,title,category,language,default_severity,description,rule_version
            from policy_rule where active=true order by code
            """,(rs,n)->new RuleView(rs.getString("code"),rs.getString("title"),
            rs.getString("category"),rs.getString("language"),rs.getString("default_severity"),
            rs.getString("description"),rs.getInt("rule_version")));
    }
    public List<ProfileView> profiles(UUID org,UUID project) {
        return jdbc.query("""
            select id,name,current_version,created_at from policy_profile
            where organization_id=? and project_id=? order by name,id
            """,(rs,n)->profile(rs),org,project);
    }
    public ProfileView profile(UUID org,UUID project,UUID id) {
        return jdbc.query("""
            select id,name,current_version,created_at from policy_profile
            where organization_id=? and project_id=? and id=?
            """,(rs,n)->profile(rs),org,project,id).stream().findFirst().orElse(null);
    }
    private ProfileView profile(ResultSet rs) throws SQLException {
        UUID id=rs.getObject("id",UUID.class);
        int version=rs.getInt("current_version");
        return new ProfileView(id,rs.getString("name"),version,
            rs.getObject("created_at",java.time.OffsetDateTime.class),choices(id,version));
    }
    private List<RuleChoice> choices(UUID profile,int version) {
        return jdbc.query("""
            select r.rule_code,r.enabled,r.severity from policy_revision_rule r
            join policy_revision v on r.revision_id=v.id
            where v.profile_id=? and v.version=? order by r.rule_code
            """,(rs,n)->new RuleChoice(rs.getString(1),rs.getBoolean(2),rs.getString(3)),
            profile,version);
    }
    public int advance(UUID org,UUID project,UUID id,int expected) {
        return jdbc.update("""
            update policy_profile set current_version=current_version+1
            where organization_id=? and project_id=? and id=? and current_version=?
            """,org,project,id,expected);
    }
    public boolean insertProfile(UUID id,UUID org,UUID project,String name) {
        return jdbc.update("""
            insert into policy_profile(id,organization_id,project_id,name)
            select ?,p.organization_id,p.id,? from iam_project p
            where p.organization_id=? and p.id=? and p.active=true
            """,id,name,org,project)==1;
    }
    public void insertRevision(UUID profile,int version,String issuer,String subject,
                               List<RuleChoice> rules) {
        UUID revision=UUID.randomUUID();
        jdbc.update("""
            insert into policy_revision(id,profile_id,version,actor_issuer,actor_subject)
            values (?,?,?,?,?)
            """,revision,profile,version,issuer,subject);
        for(RuleChoice rule:rules) {
            jdbc.update("""
                insert into policy_revision_rule(revision_id,rule_code,enabled,severity,rule_version)
                select ?,code,?,?,rule_version from policy_rule where code=?
                """,revision,rule.enabled(),rule.severity(),rule.ruleCode());
        }
    }
    public List<RevisionView> revisions(UUID profile) {
        return jdbc.query("""
            select id,version,created_at from policy_revision
            where profile_id=? order by version desc limit 50
            """,(rs,n)->new RevisionView(rs.getObject("id",UUID.class),
             rs.getInt("version"),rs.getObject("created_at",java.time.OffsetDateTime.class),
             choices(profile,rs.getInt("version"))),profile);
    }
}
