package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.api.CoverageDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.api.JavaAnalysisDtos;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Independent coverage evidence and reconciliation against immutable project data. */
@Repository
@Profile("rbac")
public class JavaCoverageRepository {
    private final JdbcTemplate jdbc;
    private final JavaAnalysisRepository analyses;
    public JavaCoverageRepository(JdbcTemplate jdbc,JavaAnalysisRepository analyses){
        this.jdbc=jdbc;this.analyses=analyses;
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
        JavaAnalysisDtos.RunView run=analyses.find(org,project,id);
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
        boolean evidence=integrityMatches(org,project,id,run,files,rules,scanned,skipped);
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
        if(run.analyzerVersion().startsWith("p10-ast-")){
            limitations.add("AST-based Java checks only; full semantic resolution, taint/data-flow and verified security are not yet available");
        }else{
            limitations.add("Legacy lexical heuristics; no Java AST, data-flow or verified security analysis");
        }
        return new CoverageView(id,verification,totalSnapshotFiles,nonJavaFiles,
            run.javaFiles(),scanned,skipped,
            enabled,executed,unsupported,files,rules,limitations);
    }
    private boolean integrityMatches(UUID org,UUID project,UUID id,
            JavaAnalysisDtos.RunView run,List<FileCoverage> files,List<RuleCoverage> rules,
            int scanned,int skipped){
        List<String> expectedPaths=jdbc.query("""
            select f.path from source_file_index f join java_analysis_run r
            on f.snapshot_id=r.snapshot_id and f.organization_id=r.organization_id
              and f.project_id=r.project_id
            where r.id=? and r.organization_id=? and r.project_id=?
              and lower(f.language)='java'
            """,(rs,n)->rs.getString(1),id,org,project);
        boolean rulesMatch=ruleSnapshotMatches(org,project,id,rules);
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
        return !rules.isEmpty() && files.size()==run.javaFiles()
            && scanned==run.scannedFiles() && skipped==run.skippedFiles()
            && rulesMatch && fileSetMatches && actualFindings!=null
            && actualFindings==run.findingCount()
            && run.sourceSha256().equals(currentIndexSha);
    }
    private boolean ruleSnapshotMatches(UUID org,UUID project,UUID id,
            List<RuleCoverage> rules){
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
        return rulesMatch;
    }
}
