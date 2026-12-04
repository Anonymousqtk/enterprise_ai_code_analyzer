package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.domain.ExternalReportParser.Issue;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class ExternalEvidenceRepository {
    public record Run(UUID id,UUID snapshotId,String engineId,String status,
        int findingCount,OffsetDateTime createdAt,int artifactCount,String failureReason){}
    public record Finding(String rule,String path,String severity,String kind){}
    private final JdbcTemplate jdbc;
    public ExternalEvidenceRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public void save(UUID id,UUID org,UUID project,UUID snapshot,String sha,
        String engine,List<Issue> issues,String issuer,String subject){
        jdbc.update("""
          insert into java_external_engine_run
          (id,organization_id,project_id,snapshot_id,snapshot_sha256,engine_id,
           status,finding_count,actor_issuer,actor_subject)
          values(?,?,?,?,?,?,'EXTERNAL_UNVERIFIED',?,?,?)
          """,id,org,project,snapshot,sha,engine,issues.size(),issuer,subject);
        for(var item:issues)jdbc.update("""
          insert into java_external_engine_issue(id,run_id,rule_id,reference_path,
             severity,evidence_kind) values(?,?,?,?,?,?)
          """,UUID.randomUUID(),id,item.rule(),item.path(),item.severity(),item.kind());
    }
    public void saveWorker(UUID id,UUID org,UUID project,UUID snapshot,String sha,
        String status,int artifacts,List<Issue> issues,String reason,
        String issuer,String subject){
        jdbc.update("""
          insert into java_external_engine_run
          (id,organization_id,project_id,snapshot_id,snapshot_sha256,engine_id,
           status,finding_count,artifact_count,failure_reason,actor_issuer,actor_subject)
          values(?,?,?,?,?,'dependency-check',?,?,?,?,?,?)
          """,id,org,project,snapshot,sha,status,issues.size(),artifacts,
            reason,issuer,subject);
        for(var item:issues)jdbc.update("""
          insert into java_external_engine_issue(id,run_id,rule_id,reference_path,
             severity,evidence_kind) values(?,?,?,?,?,?)
          """,UUID.randomUUID(),id,item.rule(),item.path(),item.severity(),item.kind());
    }
    public List<Run> runs(UUID org,UUID project,String engine){
        return jdbc.query("""
          select id,snapshot_id,engine_id,status,finding_count,created_at,artifact_count,failure_reason
          from java_external_engine_run
          where organization_id=? and project_id=? and engine_id=?
          order by created_at desc,id desc limit 30
          """,(rs,i)->new Run(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),
          rs.getString(3),rs.getString(4),rs.getInt(5),
          rs.getObject(6,OffsetDateTime.class),rs.getInt(7),rs.getString(8)),
            org,project,engine);
    }
    public List<Finding> findings(UUID org,UUID project,String engine,UUID run){
        return jdbc.query("""
          select i.rule_id,i.reference_path,i.severity,i.evidence_kind
          from java_external_engine_issue i join java_external_engine_run r on r.id=i.run_id
          where r.organization_id=? and r.project_id=? and r.engine_id=? and r.id=?
          order by i.severity,i.rule_id limit 1000
          """,(rs,i)->new Finding(rs.getString(1),rs.getString(2),
          rs.getString(3),rs.getString(4)),org,project,engine,run);
    }
}
