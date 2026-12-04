package com.enterprise.codeintelligence.modules.javaanalysis.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository;
import com.enterprise.codeintelligence.modules.javaanalysis.api.SourceEngineDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.*;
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
public class SourceEngineAnalysisService {
    private static final Semaphore SLOT=new Semaphore(1);
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;
    private final SourceIndexRepository indexes;
    private final JavaSourceReader sourceReader;
    private final SourceEngineDockerWorker worker;
    private final SourceEngineRepository repo;
    private final TransactionTemplate tx;
    public SourceEngineAnalysisService(AuthorizationGate gate,AuthenticatedIdentity identity,
        SourceIndexRepository indexes,JavaSourceReader sourceReader,
        SourceEngineDockerWorker worker,SourceEngineRepository repo,TransactionTemplate tx){
        this.gate=gate;this.identity=identity;this.indexes=indexes;
        this.sourceReader=sourceReader;this.worker=worker;this.repo=repo;this.tx=tx;
    }
    public Config config(Authentication actor,UUID org,UUID project,String engine){
        requireEngine(engine);gate.require(actor,org,project,"project:read");
        var status=worker.readiness(engine);
        String limitation="checkstyle".equals(engine)?
            "Checkstyle chỉ đối chiếu quy ước Java, không kết luận bảo mật hay logic.":
            "Semgrep Community Edition dùng 3 quy tắc Java nội bộ, chạy không cần registry; "
            +"chưa bật phân tích liên file của bản thương mại. Đây là mô tả phạm vi, không phải lỗi.";
        return new Config(status.ready(),status.ready(),status.code(),
            status.explanation(),limitation);
    }
    public Run start(Authentication actor,UUID org,UUID project,String engine,
        UUID snapshot)throws IOException{
        requireEngine(engine);
        gate.require(actor,org,project,"plugin:run");
        if(snapshot==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
            "Indexed Java snapshot is required");
        var readiness=worker.readiness(engine);
        if(!readiness.ready())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
            readiness.code()+": "+readiness.explanation());
        var indexed=indexes.view(org,project,snapshot);
        if(indexed==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "Java source index not available in this project");
        var principal=identity.resolve(actor);
        if(principal==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if(!SLOT.tryAcquire())throw new ResponseStatusException(
            HttpStatus.TOO_MANY_REQUESTS,"A source engine is already running");
        try{
            var sources=sourceReader.read(org,project,snapshot);
            if(sources.discovered()==0)throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,"Snapshot contains zero indexed Java files");
            if(!sources.skippedFiles().isEmpty())throw new ResponseStatusException(
                HttpStatus.CONFLICT,"Java files were skipped during source staging");
            SourceEngineDockerWorker.Result result;
            try{result=worker.execute(engine,sources.files());}
            catch(IOException|RuntimeException e){
                result=new SourceEngineDockerWorker.Result("FAILED",
                    "WORKER_UNAVAILABLE","unavailable",0,List.of());
            }
            UUID id=UUID.randomUUID();
            var outcome=result;
            return tx.execute(status->{
                repo.save(id,org,project,snapshot,indexed.sha256(),engine,
                    outcome.version(),worker.image(engine),outcome.status(),
                    sources.discovered(),outcome.evidenceFiles(),
                    outcome.findings(),outcome.reason(),principal.issuer(),principal.subject());
                return repo.get(org,project,engine,id);
            });
        }finally{SLOT.release();}
    }
    public List<Run> runs(Authentication actor,UUID org,UUID project,String engine){
        requireEngine(engine);gate.require(actor,org,project,"project:read");
        return repo.runs(org,project,engine);
    }
    public List<Finding> findings(Authentication actor,UUID org,UUID project,
        String engine,UUID run){
        requireEngine(engine);gate.require(actor,org,project,"project:read");
        if(repo.get(org,project,engine,run)==null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Unknown engine run");
        return repo.findings(org,project,engine,run);
    }
    private static void requireEngine(String engine){
        if(!Set.of("checkstyle","semgrep").contains(engine))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Unsupported source engine");
    }
}
