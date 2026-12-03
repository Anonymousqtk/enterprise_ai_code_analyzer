package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.api.JavaAnalysisDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.api.CoverageDtos.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.JavaHeuristicScanner.Finding;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class JavaAnalysisRepository {
    private final JdbcTemplate jdbc;
    public JavaAnalysisRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record PolicyRule(String code,int version,String severity,boolean enabled) {}
    public record PolicyRef(UUID revisionId,UUID profileId,int version,List<PolicyRule> rules) {}
    public PolicyRef policy(UUID org,UUID project,UUID profile,int version){
        return jdbc.query("""
            select v.id from policy_revision v join policy_profile p on p.id=v.profile_id
            where p.organization_id=? and p.project_id=? and p.id=? and v.version=?
            """,(rs,n)->new PolicyRef(rs.getObject("id",UUID.class),profile,version,
                selectedRules(rs.getObject("id",UUID.class))),org,project,profile,version)
            .stream().findFirst().orElse(null);
    }
    private List<PolicyRule> selectedRules(UUID revision){
        return jdbc.query("""
            select rule_code,rule_version,severity,enabled from policy_revision_rule
            where revision_id=? order by rule_code
            """,(rs,n)->new PolicyRule(rs.getString(1),rs.getInt(2),
                rs.getString(3),rs.getBoolean(4)),revision);
    }
    public void save(UUID id,UUID org,UUID project,UUID snapshot,String sha,
                     PolicyRef policy,String actorIssuer,String actorSubject,
                     String status,int discovered,int scanned,int skipped,
                     List<Finding> findings){
        jdbc.update("""
            insert into java_analysis_run(id,organization_id,project_id,snapshot_id,
                source_sha256,policy_profile_id,policy_revision_id,policy_version,analyzer_version,
                status,java_files,scanned_files,skipped_files,finding_count,
                actor_issuer,actor_subject)
            values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,org,project,snapshot,sha,policy.profileId(),policy.revisionId(),
            policy.version(),"p10-lexical-1.0",status,discovered,scanned,skipped,
            findings.size(),actorIssuer,actorSubject);
        for(Finding finding:findings){
            PolicyRule definition=policy.rules().stream().filter(r->
                r.code().equals(finding.ruleCode())).findFirst().orElseThrow();
            jdbc.update("""
                insert into java_analysis_finding(id,run_id,rule_code,rule_version,
                    severity,path,line_number,description,evidence_kind,confidence)
                values(?,?,?,?,?,?,?,?,?,?)
                """,UUID.randomUUID(),id,definition.code(),definition.version(),
                definition.severity(),finding.path(),finding.line(),
                finding.description(),finding.evidenceKind(),finding.confidence());
        }
    }
    public void saveCoverage(UUID run,List<FileCoverage> files,List<RuleCoverage> rules){
        for(var file:files){
            jdbc.update("""
                insert into java_analysis_file_coverage(run_id,path,status) values(?,?,?)
                """,run,file.path(),file.status());
        }
        for(var rule:rules){
            jdbc.update("""
                insert into java_analysis_rule_coverage(run_id,rule_code,rule_version,status)
                values(?,?,?,?)
                """,run,rule.ruleCode(),rule.ruleVersion(),rule.status());
        }
    }
    public CoverageView coverage(UUID org,UUID project,UUID id){
        RunView run=find(org,project,id);
        if(run==null)return null;
        int totalSnapshotFiles=jdbc.queryForObject("""
            select i.file_count from java_analysis_run r
            join source_index i on i.snapshot_id=r.snapshot_id
                and i.organization_id=r.organization_id and i.project_id=r.project_id
            where r.id=? and r.organization_id=? and r.project_id=?
            """,Integer.class,id,org,project);
        int nonJavaFiles=Math.max(0,totalSnapshotFiles-run.javaFiles());
        var files=jdbc.query("""
            select path,status from java_analysis_file_coverage where run_id=? order by path
            """,(rs,n)->new FileCoverage(rs.getString(1),rs.getString(2)),id);
        var rules=jdbc.query("""
            select rule_code,rule_version,status from java_analysis_rule_coverage
            where run_id=? order by rule_code
            """,(rs,n)->new RuleCoverage(rs.getString(1),rs.getInt(2),rs.getString(3)),id);
        int scanned=(int)files.stream().filter(f->"SCANNED".equals(f.status())).count();
        int skipped=files.size()-scanned;
        int enabled=(int)rules.stream().filter(r->!"DISABLED".equals(r.status())).count();
        int executed=(int)rules.stream().filter(r->"EXECUTED".equals(r.status())).count();
        int unsupported=(int)rules.stream().filter(r->"UNSUPPORTED".equals(r.status())).count();
        List<String> expectedPaths=jdbc.query("""
            select f.path from source_file_index f join java_analysis_run r
            on f.snapshot_id=r.snapshot_id and f.organization_id=r.organization_id
              and f.project_id=r.project_id
            where r.id=? and r.organization_id=? and r.project_id=?
              and lower(f.language)='java'
            """,(rs,n)->rs.getString(1),id,org,project);
        record ExpectedRule(String code,int version,boolean enabled) {}
        List<ExpectedRule> expectedRules=jdbc.query("""
            select pr.rule_code,pr.rule_version,pr.enabled from policy_revision_rule pr
            join java_analysis_run r on pr.revision_id=r.policy_revision_id
            where r.id=? and r.organization_id=? and r.project_id=?
            """,(rs,n)->new ExpectedRule(rs.getString(1),rs.getInt(2),
                rs.getBoolean(3)),id,org,project);
        Map<String,RuleCoverage> actualRules=new HashMap<>();
        for(var rule:rules)actualRules.put(rule.ruleCode(),rule);
        boolean rulesMatch=expectedRules.size()==rules.size();
        for(var expected:expectedRules){
            var item=actualRules.get(expected.code());
            if(item==null||item.ruleVersion()!=expected.version()
                ||(expected.enabled()?"DISABLED".equals(item.status())
                    :!"DISABLED".equals(item.status())))rulesMatch=false;
        }
        Set<String> actualPaths=new HashSet<>();
        for(var file:files)actualPaths.add(file.path());
        boolean fileSetMatches=expectedPaths.size()==run.javaFiles()
            && expectedPaths.size()==actualPaths.size()
            && actualPaths.equals(new HashSet<>(expectedPaths));
        Integer actualFindings=jdbc.queryForObject("""
            select count(*) from java_analysis_finding where run_id=?
            """,Integer.class,id);
        String currentIndexSha=jdbc.queryForObject("""
            select i.sha256 from source_index i join java_analysis_run r
            on i.snapshot_id=r.snapshot_id and i.organization_id=r.organization_id
              and i.project_id=r.project_id
            where r.id=? and r.organization_id=? and r.project_id=?
            """,String.class,id,org,project);
        boolean evidence=!rules.isEmpty() && files.size()==run.javaFiles()
            && scanned==run.scannedFiles() && skipped==run.skippedFiles()
            && rulesMatch && fileSetMatches && actualFindings!=null
            && actualFindings==run.findingCount()
            && run.sourceSha256().equals(currentIndexSha);
        String verification=!evidence?"UNVERIFIED":(scanned==run.javaFiles()
            && enabled>0 && enabled==executed)?"VERIFIED_LIMITED":"INCOMPLETE";
        var limitations=new ArrayList<String>();
        if(!evidence)limitations.add("Manifest, policy revision, index or findings mismatch; legacy runs require rescan");
        if(run.javaFiles()==0)limitations.add("Snapshot has no indexed Java files");
        if(nonJavaFiles>0)limitations.add(nonJavaFiles+
            " non-Java snapshot files are outside P10 analyzer scope");
        if(skipped>0)limitations.add("Some Java files were skipped; inspect per-file reasons");
        if(unsupported>0)limitations.add("Enabled policy rules have no implemented detector");
        if(enabled==0)limitations.add("No enabled policy rules");
        limitations.add("Only conservative lexical heuristics; NOT full Java, AST, data-flow or security verification");
        return new CoverageView(id,verification,totalSnapshotFiles,nonJavaFiles,
            run.javaFiles(),scanned,skipped,
            enabled,executed,unsupported,files,rules,limitations);
    }
    public RunView find(UUID org,UUID project,UUID id){
        return jdbc.query("""
            select id,snapshot_id,policy_profile_id,policy_version,source_sha256,
                analyzer_version,status,java_files,scanned_files,skipped_files,finding_count,created_at
            from java_analysis_run where organization_id=? and project_id=? and id=?
            """,runMapper(),org,project,id).stream().findFirst().orElse(null);
    }
    public List<RunView> runs(UUID org,UUID project){
        return jdbc.query("""
            select id,snapshot_id,policy_profile_id,policy_version,source_sha256,
                analyzer_version,status,java_files,scanned_files,skipped_files,finding_count,created_at
            from java_analysis_run where organization_id=? and project_id=?
            order by created_at desc,id desc limit 30
            """,runMapper(),org,project);
    }
    public List<FindingView> findings(UUID org,UUID project,UUID run){
        return jdbc.query("""
            select f.id,f.rule_code,f.rule_version,f.severity,f.path,f.line_number,
                f.description,f.evidence_kind,f.confidence
            from java_analysis_finding f join java_analysis_run r on r.id=f.run_id
            where r.organization_id=? and r.project_id=? and r.id=?
            order by f.path,f.line_number,f.rule_code limit 500
            """,(rs,n)->new FindingView(rs.getObject(1,UUID.class),rs.getString(2),
                rs.getInt(3),rs.getString(4),rs.getString(5),rs.getInt(6),
                rs.getString(7),rs.getString(8),rs.getString(9)),org,project,run);
    }
    private org.springframework.jdbc.core.RowMapper<RunView> runMapper(){
        return (rs,n)->new RunView(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),
            rs.getObject(3,UUID.class),rs.getInt(4),rs.getString(5),rs.getString(6),
            rs.getString(7),rs.getInt(8),rs.getInt(9),rs.getInt(10),rs.getInt(11),
            rs.getObject(12,java.time.OffsetDateTime.class));
    }
}
