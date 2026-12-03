package com.enterprise.codeintelligence.modules.javaanalysis.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.javaanalysis.api.JavaAnalysisDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.JavaHeuristicScanner;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.JavaHeuristicScanner.Finding;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.JavaAnalysisRepository;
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
    private final SourceIndexRepository indexes;
    private final JavaSourceReader reader;
    private final TransactionTemplate tx;
    public JavaAnalysisService(AuthorizationGate gate,AuthenticatedIdentity identity,
        JavaAnalysisRepository repo,SourceIndexRepository indexes,
        JavaSourceReader reader,TransactionTemplate tx){
        this.gate=gate;this.identity=identity;this.repo=repo;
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
            boolean unsupported=false;
            for(var rule:policy.rules()){
                active.put(rule.code(),rule.enabled());
                if(rule.enabled()&&!SUPPORTED.contains(rule.code()))unsupported=true;
            }
            List<Finding> findings=new ArrayList<>();
            int scanned=0,skipped=source.skipped();
            for(var file:source.files()){
                if(findings.size()>=MAX_FINDINGS){skipped++;continue;}
                var candidates=JavaHeuristicScanner.scan(file.path(),file.content(),active);
                if(candidates.size()>MAX_FINDINGS-findings.size()){
                    skipped++;continue; // never claim full coverage for truncated results
                }
                findings.addAll(candidates);scanned++;
            }
            String status=unsupported||skipped>0||source.discovered()==0?"PARTIAL":"COMPLETE";
            UUID id=UUID.randomUUID();
            final int scannedCount=scanned;
            final int skippedCount=skipped;
            return tx.execute(t->{
                repo.save(id,org,project,request.snapshotId(),index.sha256(),
                    policy,actorKey.issuer(),actorKey.subject(),status,source.discovered(),
                    scannedCount,skippedCount,findings);
                return repo.find(org,project,id);
            });
        }finally{SLOTS.release();}
    }
    public List<RunView> runs(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        return repo.runs(org,project);
    }
    public List<FindingView> findings(Authentication actor,UUID org,UUID project,UUID run){
        gate.require(actor,org,project,"project:read");
        if(repo.find(org,project,run)==null)throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,"Analysis run not found");
        return repo.findings(org,project,run);
    }
}
