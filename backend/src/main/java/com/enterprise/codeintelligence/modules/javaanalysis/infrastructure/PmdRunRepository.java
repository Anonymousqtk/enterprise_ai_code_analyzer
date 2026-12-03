package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.api.PmdDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.PmdReportParser;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class PmdRunRepository {
    private final JdbcTemplate jdbc;
    public PmdRunRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public void save(UUID id,UUID org,UUID project,UUID snapshot,String sha,
            String version,String image,String status,int expected,int scanned,
            List<PmdReportParser.Signal> signals,String error,String actorIssuer,
            String actorSubject){
        jdbc.update("""
            insert into java_pmd_run(id,organization_id,project_id,snapshot_id,
              snapshot_sha256,engine_version,engine_image,status,java_files,
              examined_files,finding_count,error_reason,actor_issuer,actor_subject)
            values(?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,org,project,snapshot,sha,version,image,status,expected,scanned,
            signals.size(),error,actorIssuer,actorSubject);
        for(var signal:signals){
            jdbc.update("""
                insert into java_pmd_finding(id,run_id,native_rule,path,line_number,
                    priority,description) values(?,?,?,?,?,?,?)
                """,UUID.randomUUID(),id,signal.rule(),signal.path(),signal.line(),
                signal.priority(),signal.description());
        }
    }
    public List<PmdRun> runs(UUID org,UUID project){
        return jdbc.query("""
            select id,snapshot_id,snapshot_sha256,status,engine_version,engine_image,
                java_files,examined_files,finding_count,error_reason,created_at
            from java_pmd_run where organization_id=? and project_id=?
            order by created_at desc,id desc limit 30
            """,(rs,n)->map(rs),org,project);
    }
    public PmdRun find(UUID org,UUID project,UUID id){
        return jdbc.query("""
            select id,snapshot_id,snapshot_sha256,status,engine_version,engine_image,
                java_files,examined_files,finding_count,error_reason,created_at
            from java_pmd_run where organization_id=? and project_id=? and id=?
            """,(rs,n)->map(rs),org,project,id).stream().findFirst().orElse(null);
    }
    public List<PmdFinding> findings(UUID org,UUID project,UUID id){
        return jdbc.query("""
            select f.id,f.native_rule,f.path,f.line_number,f.priority,f.description,
                f.evidence_kind from java_pmd_finding f
            join java_pmd_run r on r.id=f.run_id
            where r.organization_id=? and r.project_id=? and r.id=?
            order by f.priority,f.path,f.line_number limit 500
            """,(rs,n)->new PmdFinding(rs.getObject(1,UUID.class),rs.getString(2),
                rs.getString(3),rs.getInt(4),rs.getInt(5),rs.getString(6),
                rs.getString(7)),org,project,id);
    }
    private static PmdRun map(java.sql.ResultSet rs)throws java.sql.SQLException{
        return new PmdRun(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),
            rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),
            rs.getInt(7),rs.getInt(8),rs.getInt(9),rs.getString(10),
            rs.getObject(11,java.time.OffsetDateTime.class));
    }
}
