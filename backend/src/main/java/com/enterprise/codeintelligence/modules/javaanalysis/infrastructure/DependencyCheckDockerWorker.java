package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.domain.ExternalReportParser;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.ExternalReportParser.Issue;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Offline, digest-pinned OWASP Dependency-Check execution; no build or NVD download. */
@Component
@Profile("rbac")
public class DependencyCheckDockerWorker {
    private static final Logger LOG = LoggerFactory.getLogger(DependencyCheckDockerWorker.class);
    public record Status(boolean ready,String reason){}
    public record Outcome(String status,String reason,int artifacts,List<Issue> issues){}
    @Value("${p10.dependency-check.maven-image:}")
    private String mavenImage = "";
    @Value("${p10.dependency-check.maven-cache-dir:}")
    private String mavenCacheDir = "";
    private final boolean enabled;
    private final String image;
    private final Path database;
    private final DependencyArtifactReader reader;
    private final ObjectMapper json;
    public DependencyCheckDockerWorker(
        @Value("${p10.dependency-check.enabled:false}") boolean enabled,
        @Value("${p10.dependency-check.image:}") String image,
        @Value("${p10.dependency-check.data-dir:}") String dataDir,
        DependencyArtifactReader reader,ObjectMapper json){
        this.enabled=enabled;this.image=image;this.reader=reader;this.json=json;
        this.database=dataDir.isBlank()?null:Path.of(dataDir).toAbsolutePath().normalize();
    }
    public Status readiness(){
        if(!enabled)return new Status(false,"DEPENDENCY_WORKER_DISABLED");
        if(!image.matches("^(docker\\.io/)?owasp/dependency-check@sha256:[a-f0-9]{64}$"))
            return new Status(false,"DEPENDENCY_IMAGE_DIGEST_REQUIRED");
        if(database==null||!Files.isDirectory(database)||Files.isSymbolicLink(database))
            return new Status(false,"DEPENDENCY_DATABASE_REQUIRED");
        Path databaseFile=database.resolve("odc.mv.db");
        try{
            if(!Files.isRegularFile(databaseFile)||Files.isSymbolicLink(databaseFile)
                ||Files.size(databaseFile)==0)
                return new Status(false,"DEPENDENCY_DATABASE_NOT_POPULATED");
        }catch(IOException e){
            return new Status(false,"DEPENDENCY_DATABASE_UNAVAILABLE");
        }
        try{
            var p=new ProcessBuilder("docker","image","inspect",image)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if(!p.waitFor(6,TimeUnit.SECONDS)){
                p.destroyForcibly();return new Status(false,"DOCKER_TIMEOUT");
            }
            return p.exitValue()==0?new Status(true,"READY"):
                new Status(false,"DEPENDENCY_IMAGE_NOT_LOCAL");
        }catch(IOException e){return new Status(false,"DOCKER_UNAVAILABLE");}
        catch(InterruptedException e){
            Thread.currentThread().interrupt();return new Status(false,"WORKER_INTERRUPTED");
        }
    }
    public Outcome execute(UUID org,UUID project,UUID snapshot)throws IOException{
        Status ready=readiness();
        if(!ready.ready())return new Outcome("BLOCKED",ready.reason(),0,List.of());
        Path root=Files.createTempDirectory("p15-dependency-");
        String container="p15-owasp-"+UUID.randomUUID().toString().replace("-","");
        try{
            Path scan=Files.createDirectory(root.resolve("scan"));
            Path output=Files.createDirectory(root.resolve("report"));
            var staged=reader.stage(org,project,snapshot,scan);
            int artifacts = staged.artifacts();
            if(artifacts==0 && staged.manifests()>0){
                Path resolved=Files.createDirectory(root.resolve("resolved"));
                var result=OfflineMavenDependencyResolver.resolve(scan,resolved,mavenImage,mavenCacheDir);
                if(result.artifacts()==0)
                    return new Outcome("BLOCKED",result.reason(),0,List.of());
                scan=resolved;
                artifacts=result.artifacts();
            }
            if(artifacts==0)
                return new Outcome("BLOCKED","NO_DEPENDENCY_ARTIFACTS",0,List.of());
            List<String> cmd=new ArrayList<>(List.of(
                "docker","run","--rm","--name",container,"--pull=never","--network=none",
                "--read-only","--cap-drop=ALL","--security-opt=no-new-privileges",
                "--pids-limit=128","--memory=2048m","--cpus=1",
                "--tmpfs=/tmp:rw,nosuid,size=256m",
                "--mount","type=bind,source="+scan+",target=/scan,readonly",
                "--mount","type=bind,source="+output+",target=/report",
                "--mount","type=bind,source="+database+",target=/data",
                "--entrypoint","/usr/share/dependency-check/bin/dependency-check.sh",
                image,"--scan","/scan","--out","/report","--format","JSON",
                "--data","/data","--noupdate","--disableCentral","--disableOssIndex",
                "--disableHostedSuppressions","--disableNodeJS","--disableAssembly"));
            var outcome=run(cmd,output,container,artifacts);
            return outcome;
        }finally{
            cleanupContainer(container);
            try(var walk=Files.walk(root)){
                for(var file:walk.sorted(Comparator.reverseOrder()).toList())
                    Files.deleteIfExists(file);
            }
        }
    }
    private Outcome run(List<String> command,Path output,String container,int artifacts)
        throws IOException{
        Path errors=Files.createTempFile("p15-owasp-",".err");
        try{
            var process=new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(errors.toFile()).start();
            if(!process.waitFor(300,TimeUnit.SECONDS)){
                process.destroyForcibly();cleanupContainer(container);
                return new Outcome("TIMED_OUT","WORKER_TIMEOUT",artifacts,List.of());
            }
            if(process.exitValue()!=0){
                String reason = "DEPENDENCY_ENGINE_EXIT_" + process.exitValue();
                // The engine's stderr is untrusted and may include local paths, tokens
                // or source-derived text. Do not log or expose raw lines.
                String diagnostic = classifyEngineError(errors);
                if (diagnostic != null) reason = diagnostic;
                LOG.warn("P10 OWASP Dependency-Check failed: exitCode={}, diagnostic={}, artifacts={}",
                    process.exitValue(), diagnostic == null ? "UNCLASSIFIED" : diagnostic, artifacts);
                return new Outcome("FAILED",reason,artifacts,List.of());
            }
            Path report=output.resolve("dependency-check-report.json");
            if(!Files.isRegularFile(report)||Files.isSymbolicLink(report))
                return new Outcome("FAILED","DEPENDENCY_REPORT_MISSING",artifacts,List.of());
            if(Files.size(report)>2_000_000)
                return new Outcome("FAILED","REPORT_TOO_LARGE",artifacts,List.of());
            try{
                String body=Files.readString(report,StandardCharsets.UTF_8);
                var root=json.readTree(body);
                if(root==null||!root.path("dependencies").isArray())
                    return new Outcome("FAILED","DEPENDENCY_REPORT_INVALID",artifacts,List.of());
                if(root.path("dependencies").isEmpty())
                    return new Outcome("BLOCKED","NO_COMPONENT_IDENTITIES",artifacts,List.of());
                var issues=ExternalReportParser.dependencyCheck(body,json);
                return new Outcome("SUCCEEDED",null,artifacts,issues);
            }catch(RuntimeException bad){
                return new Outcome("FAILED","DEPENDENCY_REPORT_INVALID",artifacts,List.of());
            }
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();cleanupContainer(container);
            return new Outcome("FAILED","WORKER_INTERRUPTED",artifacts,List.of());
        }finally{Files.deleteIfExists(errors);}
    }
    /** Fixed diagnostic codes only; raw engine logs must not escape the worker. */
    static String classifyEngineError(Path errors) throws IOException {
        if (Files.size(errors) > 1_000_000) return "DEPENDENCY_ENGINE_LOG_LIMIT";
        String value = Files.readString(errors, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        if (value.contains("database is locked") || value.contains("database may be already in use")
            || value.contains("file is locked")) return "DEPENDENCY_DATABASE_LOCKED";
        if (value.contains("unable to connect to the database") || value.contains("database connection")
            || value.contains("database is corrupt") || value.contains("wrong database version"))
            return "DEPENDENCY_DATABASE_OPEN_FAILED";
        if (value.contains("permission denied") || value.contains("read-only file system")
            || value.contains("accessdeniedexception") || value.contains("access is denied"))
            return "DEPENDENCY_ENGINE_PERMISSION_DENIED";
        if (value.contains("outofmemoryerror") || value.contains("java heap space"))
            return "DEPENDENCY_ENGINE_OUT_OF_MEMORY";
        if (value.contains("unrecognized option") || value.contains("unrecognized argument")
            || value.contains("error parsing command line"))
            return "DEPENDENCY_ENGINE_UNSUPPORTED_OPTION";
        return null;
    }

    private static void cleanupContainer(String name){
        try{
            var p=new ProcessBuilder("docker","rm","-f",name)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if(!p.waitFor(8,TimeUnit.SECONDS))p.destroyForcibly();
        }catch(IOException ignored){}
        catch(InterruptedException e){Thread.currentThread().interrupt();}
    }
}
