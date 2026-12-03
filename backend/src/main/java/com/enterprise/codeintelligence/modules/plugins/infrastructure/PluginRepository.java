package com.enterprise.codeintelligence.modules.plugins.infrastructure;

import com.enterprise.codeintelligence.modules.plugins.api.PluginDtos.*;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class PluginRepository {
    private final JdbcTemplate jdbc;
    public PluginRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public List<PluginView> plugins(){
        return jdbc.query("""
            select id,version,display_name,capability,coverage_language,trust_state,enabled
            from plugin_registry order by id
            """,(rs,n)->new PluginView(rs.getString("id"),rs.getString("version"),
            rs.getString("display_name"),rs.getString("capability"),
            rs.getString("coverage_language"),rs.getString("trust_state"),
            rs.getBoolean("enabled")));
    }

    public PluginView approved(String id){
        return plugins().stream().filter(p->p.id().equals(id) && p.enabled()
            && "APPROVED".equals(p.trustState())).findFirst().orElse(null);
    }

    public record IndexRef(String sha256,int files,int lines) {}
    public IndexRef indexed(UUID org,UUID project,UUID snapshot){
        return jdbc.query("""
            select sha256,file_count,line_count from source_index
            where organization_id=? and project_id=? and snapshot_id=?
            """,(rs,n)->new IndexRef(rs.getString("sha256"),
                rs.getInt("file_count"),rs.getInt("line_count")),
            org,project,snapshot).stream().findFirst().orElse(null);
    }

    public RunView insert(UUID id,UUID org,UUID project,UUID snapshot,
                          PluginView plugin,IndexRef source,
                          String issuer,String subject,String status,
                          String reason,int duration){
        jdbc.update("""
            insert into plugin_sandbox_run(id,organization_id,project_id,snapshot_id,
             plugin_id,plugin_version,indexed_sha256,actor_issuer,actor_subject,
             status,reason,input_files,input_lines,duration_ms)
            values(?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,org,project,snapshot,plugin.id(),plugin.version(),
            source.sha256(),issuer,subject,status,reason,source.files(),
            source.lines(),duration);
        return find(org,project,id);
    }

    public RunView find(UUID org,UUID project,UUID id){
        return jdbc.query("""
            select id,snapshot_id,plugin_id,plugin_version,indexed_sha256,status,
                   reason,input_files,input_lines,duration_ms,created_at
            from plugin_sandbox_run
            where organization_id=? and project_id=? and id=?
            """,mapper(),org,project,id).stream().findFirst().orElse(null);
    }

    public List<RunView> runs(UUID org,UUID project){
        return jdbc.query("""
            select id,snapshot_id,plugin_id,plugin_version,indexed_sha256,status,
                   reason,input_files,input_lines,duration_ms,created_at
            from plugin_sandbox_run where organization_id=? and project_id=?
            order by created_at desc,id desc limit 50
            """,mapper(),org,project);
    }

    private org.springframework.jdbc.core.RowMapper<RunView> mapper(){
        return (rs,n)->new RunView(rs.getObject("id",UUID.class),
            rs.getObject("snapshot_id",UUID.class),rs.getString("plugin_id"),
            rs.getString("plugin_version"),rs.getString("indexed_sha256"),
            rs.getString("status"),rs.getString("reason"),rs.getInt("input_files"),
            rs.getInt("input_lines"),rs.getInt("duration_ms"),
            rs.getObject("created_at",java.time.OffsetDateTime.class));
    }
}
