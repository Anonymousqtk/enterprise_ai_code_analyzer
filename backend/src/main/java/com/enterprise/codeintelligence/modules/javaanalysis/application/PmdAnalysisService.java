package com.enterprise.codeintelligence.modules.javaanalysis.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository;
import com.enterprise.codeintelligence.modules.javaanalysis.api.PmdDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.*;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** PMD execution is an independently audited engine run, not an AST policy run. */
@Service
@Profile("rbac")
public class PmdAnalysisService {
    private static final Semaphore SLOTS=new Semaphore(1);
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;
    private final SourceIndexRepository indexes;
    private final JavaSourceReader reader;
    private final PmdDockerWorker worker;
    private final PmdRunRepository repo;
    private final TransactionTemplate tx;
    public PmdAnalysisService(AuthorizationGate gate,AuthenticatedIdentity identity,
        SourceIndexRepository indexes,JavaSourceReader reader,PmdDockerWorker worker,
        PmdRunRepository repo,TransactionTemplate tx){
        this.gate=gate;this.identity=identity;this.indexes=indexes;
        this.reader=reader;this.worker=worker;this.repo=repo;this.tx=tx;
    }
    public record Config(boolean enabled,boolean ready,String reasonCode,
        String nextStep,String mode,String limitation){}
    public Config config(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        var readiness=worker.readiness();
        return new Config(worker.configured(),readiness.ready(),readiness.code(),
            readiness.instruction(),"PMD_SOURCE_ONLY",
            "Explicit opt-in required. PMD is not bound to P09 rules, does not perform"
            +" source-to-sink taint or certify all Java files.");
    }
    public PmdRun start(Authentication actor,UUID org,UUID project,UUID snapshot)
        throws IOException {
        gate.require(actor,org,project,"plugin:run");
        if(snapshot==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
            "An indexed snapshot is required");
        var readiness=worker.readiness();
        if(!readiness.ready())throw new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE,readiness.code()+": "+readiness.instruction());
        var index=indexes.view(org,project,snapshot);
        if(index==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "Indexed project snapshot not found");
        var principal=identity.resolve(actor);
        if(principal==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if(!SLOTS.tryAcquire())throw new ResponseStatusException(
            HttpStatus.TOO_MANY_REQUESTS,"PMD worker already processing a run");
        try{
            var source=reader.read(org,project,snapshot);
            if(source.discovered()==0)throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,"No indexed Java files in snapshot");
            if(!source.skippedFiles().isEmpty())throw new ResponseStatusException(
                HttpStatus.CONFLICT,"Java file reading incomplete; PMD run blocked");
            PmdDockerWorker.Result result;
            try{
                result=worker.execute(source.files());
            }catch(IOException|RuntimeException failure){
                result=new PmdDockerWorker.Result("FAILED","PMD_WORKER_UNAVAILABLE",
                    0,"unavailable",List.of());
            }
            var captured=result;
            UUID id=UUID.randomUUID();
            return tx.execute(t->{
                repo.save(id,org,project,snapshot,index.sha256(),captured.version(),
                    worker.image(),captured.status(),source.discovered(),
                    captured.examinedFiles(),captured.findings(),captured.reason(),
                    principal.issuer(),principal.subject());
                return repo.find(org,project,id);
            });
        }finally{SLOTS.release();}
    }
    public List<PmdRun> runs(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        return repo.runs(org,project);
    }
    public List<PmdFinding> findings(Authentication actor,UUID org,UUID project,UUID id){
        gate.require(actor,org,project,"project:read");
        if(repo.find(org,project,id)==null)throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,"PMD run not found");
        return repo.findings(org,project,id);
    }
}
