package com.enterprise.codeintelligence.modules.javaanalysis.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.*;
import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Read-only, bounded source context for one actual finding in an authorized historical run. */
@Service
@Profile("rbac")
public class JavaFindingContextService {
    public record Context(String path,int lineNumber,int startLine,int endLine,
        String code,boolean redacted,String snapshotSha256){}
    private static final Pattern CREDENTIAL=Pattern.compile(
        "(?i)\\b(password|passwd|secret|token|api[_-]?key|clientsecret|accesskey)"
        +"\\b\\s*(?:=|:)\\s*\\\"[^\\\"]*\\\"");
    private final AuthorizationGate gate;
    private final JavaAnalysisRepository ast;
    private final PmdRunRepository pmd;
    private final SourceEngineRepository sources;
    private final JavaSourceReader reader;
    public JavaFindingContextService(AuthorizationGate gate,JavaAnalysisRepository ast,
        PmdRunRepository pmd,SourceEngineRepository sources,JavaSourceReader reader){
        this.gate=gate;this.ast=ast;this.pmd=pmd;this.sources=sources;this.reader=reader;
    }
    public Context find(Authentication actor,UUID org,UUID project,String engine,
        UUID runId,UUID findingId)throws IOException{
        gate.require(actor,org,project,"project:read");
        if(runId==null||findingId==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Finding and run required");
        UUID snapshot;String sha;String path;int line;boolean hideLine=false;
        if("AST".equals(engine)){
            var run=ast.find(org,project,runId);
            if(run==null)throw missing();
            var match=ast.findings(org,project,runId).stream()
                .filter(f->f.id().equals(findingId)).findFirst().orElseThrow(
                    JavaFindingContextService::missing);
            snapshot=run.snapshotId();sha=run.sourceSha256();
            path=match.path();line=match.lineNumber();
            hideLine="JAVA_HARDCODED_SECRET".equals(match.ruleCode());
        }else if("PMD".equals(engine)){
            var run=pmd.find(org,project,runId);
            if(run==null)throw missing();
            var match=pmd.findings(org,project,runId).stream()
                .filter(f->f.id().equals(findingId)).findFirst().orElseThrow(
                    JavaFindingContextService::missing);
            snapshot=run.snapshotId();sha=run.snapshotSha256();
            path=match.path();line=match.lineNumber();
        }else if("Checkstyle".equals(engine)||"Semgrep".equals(engine)){
            String id="Checkstyle".equals(engine)?"checkstyle":"semgrep";
            var run=sources.get(org,project,id,runId);
            if(run==null)throw missing();
            var match=sources.findings(org,project,id,runId).stream()
                .filter(f->f.id().equals(findingId)).findFirst().orElseThrow(
                    JavaFindingContextService::missing);
            snapshot=run.snapshotId();sha=run.snapshotSha256();
            path=match.path();line=match.lineNumber();
        }else throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unknown engine");
        var result=reader.read(org,project,snapshot);
        var target=result.files().stream().filter(f->f.path().equals(path))
            .findFirst().orElseThrow(JavaFindingContextService::missing);
        var lines=Arrays.asList(target.content().split("\\R",-1));
        if(line<1||line>lines.size())throw missing();
        int from=Math.max(1,line-4),to=Math.min(lines.size(),line+4);
        boolean redacted=false;
        var output=new StringBuilder();
        for(int n=from;n<=to;n++){
            String value=lines.get(n-1);
            if(hideLine&&n==line){value="// [REDACTED: potential secret literal]";redacted=true;}
            else {
                String clean=CREDENTIAL.matcher(value).replaceAll("$1 = \"[REDACTED]\"");
                if(!clean.equals(value))redacted=true;
                value=clean;
            }
            if(value.length()>320)value=value.substring(0,320)+"…";
            output.append(n).append("  ").append(value).append('\n');
        }
        return new Context(path,line,from,to,output.toString(),redacted,sha);
    }
    private static ResponseStatusException missing(){
        return new ResponseStatusException(HttpStatus.NOT_FOUND,
            "Finding or indexed Java source not available for this project/run");
    }
}
