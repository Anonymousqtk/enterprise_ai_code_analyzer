package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;
import com.enterprise.codeintelligence.modules.javaanalysis.api.SourceEngineDtos.*;
import java.util.List;
import java.util.UUID;
import java.time.OffsetDateTime;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class SourceEngineRepository {
    private final JdbcTemplate jdbc;
    public SourceEngineRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public void save(UUID id,UUID org,UUID project,UUID snapshot,String sha,
        String engine,String version,String image,String status,int files,int examined,
        List<Signal> signals,String failure,String issuer,String subject){
        jdbc.update("""
          insert into java_source_engine_run(id,organization_id,project_id,snapshot_id,
          snapshot_sha256,engine_id,engine_version,image_digest,status,java_files,
          evidence_files,finding_count,failure_reason,actor_issuer,actor_subject)
          values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
          """,id,org,project,snapshot,sha,engine,version,image,status,files,
            examined,signals.size(),failure,issuer,subject);
        for(var signal:signals)jdbc.update("""
          insert into java_source_engine_finding(id,run_id,native_rule,path,line_number,
          priority,description,evidence_kind) values(?,?,?,?,?,?,?,?)
          """,UUID.randomUUID(),id,signal.rule(),signal.path(),signal.line(),
            signal.priority(),"Engine reported "+signal.rule()+"; inspect the source location.",
            signal.kind());
    }
    public List<Run> runs(UUID org,UUID project,String engine){
        return jdbc.query("""
          select id,snapshot_id,snapshot_sha256,engine_id,engine_version,status,
          java_files,evidence_files,finding_count,failure_reason,created_at
          from java_source_engine_run where organization_id=? and project_id=?
          and engine_id=? order by created_at desc,id desc limit 30
          """,(rs,i)->map(rs),org,project,engine);
    }
    public Run get(UUID org,UUID project,String engine,UUID id){
        return jdbc.query("""
          select id,snapshot_id,snapshot_sha256,engine_id,engine_version,status,
          java_files,evidence_files,finding_count,failure_reason,created_at
          from java_source_engine_run where organization_id=? and project_id=?
          and engine_id=? and id=?
          """,(rs,i)->map(rs),org,project,engine,id).stream().findFirst().orElse(null);
    }
    public List<Finding> findings(UUID org,UUID project,String engine,UUID id){
        return jdbc.query("""
          select f.id,f.native_rule,f.path,f.line_number,f.priority,f.description,f.evidence_kind
          from java_source_engine_finding f join java_source_engine_run r on r.id=f.run_id
          where r.organization_id=? and r.project_id=? and r.engine_id=? and r.id=?
          order by f.priority,f.path,f.line_number limit 5000
          """,(rs,i)->new Finding(rs.getObject(1,UUID.class),rs.getString(2),
          rs.getString(3),rs.getInt(4),rs.getInt(5),rs.getString(6),rs.getString(7)),
          org,project,engine,id);
    }
    private static Run map(java.sql.ResultSet rs)throws java.sql.SQLException{
        return new Run(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),
          rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),
          rs.getInt(7),rs.getInt(8),rs.getInt(9),rs.getString(10),
          rs.getObject(11,OffsetDateTime.class));
    }
}
