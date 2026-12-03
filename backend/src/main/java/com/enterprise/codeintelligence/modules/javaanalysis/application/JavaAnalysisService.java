package com.enterprise.codeintelligence.modules.javaanalysis.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.javaanalysis.api.JavaAnalysisDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.api.CoverageDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.JavaHeuristicScanner;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.JavaHeuristicScanner.Finding;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.JavaAnalysisRepository;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.JavaCoverageRepository;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.JavaSourceReader;
import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class JavaAnalysisService {
    private static final Semaphore SLOTS=new Semaphore(2);
    private static final int MAX_FINDINGS=500;
    private static final Set<String> SUPPORTED=Set.of(
        "JAVA_SQL_CONCAT","JAVA_HARDCODED_SECRET","JAVA_UNUSED_IMPORT");
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;
    private final JavaAnalysisRepository repo;
    private final JavaCoverageRepository coverage;
    private final SourceIndexRepository indexes;
    private final JavaSourceReader reader;
    private final TransactionTemplate tx;
    public JavaAnalysisService(AuthorizationGate gate,AuthenticatedIdentity identity,
        JavaAnalysisRepository repo,JavaCoverageRepository coverage,SourceIndexRepository indexes,
        JavaSourceReader reader,TransactionTemplate tx){
        this.gate=gate;this.identity=identity;this.repo=repo;this.coverage=coverage;
        this.indexes=indexes;this.reader=reader;this.tx=tx;
    }
    public RunView start(Authentication actor,UUID org,UUID project,
                         StartRequest request) throws IOException{
        gate.require(actor,org,project,"plugin:run");
        if(request==null||request.snapshotId()==null||request.policyProfileId()==null
            ||request.policyVersion()<1)throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,"Snapshot and immutable policy revision required");
        var index=indexes.view(org,project,request.snapshotId());
        if(index==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "P07 indexed snapshot required");
        var policy=repo.policy(org,project,request.policyProfileId(),request.policyVersion());
        if(policy==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "Authorized policy revision not found");
        var actorKey=identity.resolve(actor);
        if(actorKey==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if(!SLOTS.tryAcquire())throw new ResponseStatusException(
            HttpStatus.TOO_MANY_REQUESTS,"Java analysis capacity reached");
        try{
            var source=reader.read(org,project,request.snapshotId());
            Map<String,Boolean> active=new HashMap<>();
            List<RuleCoverage> rules=new ArrayList<>();
            boolean unsupported=false;
            int enabledCount=0,executedCount=0;
            for(var rule:policy.rules()){
                boolean supported=SUPPORTED.contains(rule.code());
                active.put(rule.code(),rule.enabled()&&supported);
                String state=!rule.enabled()?"DISABLED":supported?"EXECUTED":"UNSUPPORTED";
                rules.add(new RuleCoverage(rule.code(),rule.version(),state));
                if(rule.enabled())enabledCount++;
                if("EXECUTED".equals(state))executedCount++;
                if("UNSUPPORTED".equals(state))unsupported=true;
            }
            List<Finding> findings=new ArrayList<>();
            List<FileCoverage> files=new ArrayList<>();
            for(var skipped:source.skippedFiles())
                files.add(new FileCoverage(skipped.path(),skipped.status()));
            int scanned=0,skipped=source.skippedFiles().size();
            for(var file:source.files()){
                if(findings.size()>=MAX_FINDINGS){
                    skipped++;files.add(new FileCoverage(file.path(),"SKIPPED_FINDING_LIMIT"));
                    continue;
                }
                boolean longLine=file.content().lines().anyMatch(line->line.length()>4096);
                boolean importLimit=Boolean.TRUE.equals(active.get("JAVA_UNUSED_IMPORT"))
                    && (file.content().length()>32768
                        || file.content().lines().anyMatch(line->line.length()>512
                            && line.stripLeading().startsWith("import ")));
                if(longLine||importLimit){
                    skipped++;files.add(new FileCoverage(file.path(),"SKIPPED_SCANNER_LIMIT"));
                    continue;
                }
                var candidates=JavaHeuristicScanner.scan(file.path(),file.content(),active);
                if(candidates.size()>MAX_FINDINGS-findings.size()){
                    skipped++;files.add(new FileCoverage(file.path(),"SKIPPED_FINDING_LIMIT"));
                    continue;
                }
                findings.addAll(candidates);
                files.add(new FileCoverage(file.path(),"SCANNED"));
                scanned++;
            }
            Set<String> indexedJava=new HashSet<>();
            index.files().forEach(file->{
                if("Java".equalsIgnoreCase(file.language()))indexedJava.add(file.path());
            });
            Set<String> accounted=new HashSet<>();
            for(var file:files){
                if(!accounted.add(file.path()))throw new ResponseStatusException(
                    HttpStatus.CONFLICT,"Duplicate file coverage evidence");
            }
            if(!indexedJava.equals(accounted)||source.discovered()!=accounted.size()
                ||scanned+skipped!=source.discovered())
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Source and analysis file manifests do not reconcile");
            if(scanned==0){
                rules.replaceAll(r->"EXECUTED".equals(r.status())
                    ?new RuleCoverage(r.ruleCode(),r.ruleVersion(),"NOT_RUN_NO_FILES"):r);
            }
            String status=unsupported||skipped>0||source.discovered()==0
                ||enabledCount==0?"PARTIAL":"COMPLETE";
            UUID id=UUID.randomUUID();
            final int scannedCount=scanned;
            final int skippedCount=skipped;
            return tx.execute(t->{
                repo.save(id,org,project,request.snapshotId(),index.sha256(),
                    policy,actorKey.issuer(),actorKey.subject(),status,source.discovered(),
                    scannedCount,skippedCount,findings);
                coverage.saveCoverage(id,files,rules);
                return repo.find(org,project,id);
            });
        }finally{SLOTS.release();}
    }
    public List<RunView> runs(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        return repo.runs(org,project);
    }
    public CoverageView coverage(Authentication actor,UUID org,UUID project,UUID run){
        gate.require(actor,org,project,"project:read");
        if(repo.find(org,project,run)==null)throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,"Analysis run not found");
        return coverage.coverage(org,project,run);
    }
    public List<FindingView> findings(Authentication actor,UUID org,UUID project,UUID run){
        gate.require(actor,org,project,"project:read");
        if(repo.find(org,project,run)==null)throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,"Analysis run not found");
        return repo.findings(org,project,run);
    }
}
