package com.enterprise.codeintelligence.modules.javaanalysis.application;

import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository;
import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.ExternalReportParser;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class ExternalAnalysisService {
    private static final java.util.concurrent.Semaphore DEPENDENCY_SLOT=
        new java.util.concurrent.Semaphore(1);
    public record Config(boolean ready,String reason,String limitation){}
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identities;
    private final SourceIndexRepository index;
    private final ExternalEvidenceRepository repo;
    private final SonarQubeReportClient sonar;
    private final DependencyCheckDockerWorker dependency;
    private final TransactionTemplate tx;
    private final tools.jackson.databind.ObjectMapper json;
    public ExternalAnalysisService(AuthorizationGate gate,AuthenticatedIdentity identities,
        SourceIndexRepository index,ExternalEvidenceRepository repo,
        SonarQubeReportClient sonar,DependencyCheckDockerWorker dependency,TransactionTemplate tx,
        tools.jackson.databind.ObjectMapper json){
        this.gate=gate;this.identities=identities;this.index=index;this.repo=repo;
        this.sonar=sonar;this.dependency=dependency;this.tx=tx;this.json=json;
    }
    public Config config(Authentication actor,UUID org,UUID project,String engine){
        check(engine);gate.require(actor,org,project,"project:read");
        if("dependency-check".equals(engine))
            return new Config(dependency.readiness().ready(),
                dependency.readiness().reason(),
                "P15: offline Docker scan of dependency artifacts in indexed snapshot. "+ 
                "NVD database must be preloaded, no build/dependency resolution or network; limited scope.");
        return new Config(sonar.configured(),sonar.configured()
            ?"READY_EXTERNAL_SYNC":"SONAR_CONFIG_REQUIRED",
            "Read-only SonarQube issues from a completed external analysis; no Java scan or snapshot coverage proof.");
    }
    public ExternalEvidenceRepository.Run importDependency(Authentication actor,UUID org,
        UUID project,UUID snapshot,String report){
        gate.require(actor,org,project,"plugin:run");
        return save(actor,org,project,snapshot,"dependency-check",
            ExternalReportParser.dependencyCheck(report,json));
    }
    public ExternalEvidenceRepository.Run scanDependency(Authentication actor,UUID org,
        UUID project,UUID snapshot){
        gate.require(actor,org,project,"plugin:run");
        var indexed=requiredIndex(org,project,snapshot);
        var principal=identities.resolve(actor);
        if(principal==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if(!DEPENDENCY_SLOT.tryAcquire())throw new ResponseStatusException(
            HttpStatus.TOO_MANY_REQUESTS,"DEPENDENCY_WORKER_BUSY");
        DependencyCheckDockerWorker.Outcome outcome;
        try{
            try{outcome=dependency.execute(org,project,snapshot);}
            catch(java.io.IOException|RuntimeException e){
                outcome=new DependencyCheckDockerWorker.Outcome(
                    "FAILED","DEPENDENCY_WORKER_UNAVAILABLE",0,List.of());
            }
        }finally{DEPENDENCY_SLOT.release();}
        UUID id=UUID.randomUUID();
        var result=outcome;
        return tx.execute(transaction->{
            repo.saveWorker(id,org,project,snapshot,indexed.sha256(),
                result.status().equals("SUCCEEDED")?"SUCCEEDED_LIMITED":result.status(),
                result.artifacts(),result.issues(),result.reason(),
                principal.issuer(),principal.subject());
            return repo.runs(org,project,"dependency-check").stream()
                .filter(run->run.id().equals(id)).findFirst().orElseThrow();
        });
    }
    public ExternalEvidenceRepository.Run syncSonar(Authentication actor,UUID org,
        UUID project,UUID snapshot){
        gate.require(actor,org,project,"plugin:run");
        var indexed=requiredIndex(org,project,snapshot);
        if(!sonar.configured())throw new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE,"SONAR_CONFIG_REQUIRED");
        if(!sonar.matchesSnapshot(indexed.sha256()))throw new ResponseStatusException(
            HttpStatus.CONFLICT,"SONAR_SNAPSHOT_BINDING_MISMATCH");
        return save(actor,org,project,snapshot,"sonarqube",sonar.fetchIssues());
    }
    public List<ExternalEvidenceRepository.Run> runs(Authentication actor,UUID org,
        UUID project,String engine){
        check(engine);gate.require(actor,org,project,"project:read");
        return repo.runs(org,project,engine);
    }
    public List<ExternalEvidenceRepository.Finding> findings(Authentication actor,UUID org,
        UUID project,String engine,UUID run){
        check(engine);gate.require(actor,org,project,"project:read");
        return repo.findings(org,project,engine,run);
    }
    private ExternalEvidenceRepository.Run save(Authentication actor,UUID org,
        UUID project,UUID snapshot,String engine,List<ExternalReportParser.Issue> issues){
        var indexed=requiredIndex(org,project,snapshot);
        var principal=identities.resolve(actor);
        if(principal==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        UUID id=UUID.randomUUID();
        return tx.execute(transaction->{
            repo.save(id,org,project,snapshot,indexed.sha256(),engine,
                issues,principal.issuer(),principal.subject());
            return repo.runs(org,project,engine).stream()
                .filter(run->run.id().equals(id)).findFirst().orElseThrow();
        });
    }
    private com.enterprise.codeintelligence.modules.explorer.api.ExplorerDtos.IndexView requiredIndex(UUID org,UUID project,UUID snapshot){
        if(snapshot==null)throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,"SNAPSHOT_REQUIRED");
        var indexed=index.view(org,project,snapshot);
        if(indexed==null)throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,"INDEXED_SNAPSHOT_REQUIRED");
        return indexed;
    }
    private static void check(String engine){
        if(!Set.of("sonarqube","dependency-check").contains(engine))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"EXTERNAL_ENGINE_UNKNOWN");
    }
}
