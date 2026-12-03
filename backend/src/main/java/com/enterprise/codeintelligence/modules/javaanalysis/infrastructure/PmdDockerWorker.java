package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.domain.PmdReportParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Opt-in single-purpose Docker PMD worker. No shell or user-controlled Docker flags. */
@Component
@Profile("rbac")
public class PmdDockerWorker {
    public record Result(String status,String reason,int examinedFiles,
        String version,List<PmdReportParser.Signal> findings){}
    private final String image;
    private final boolean enabled;
    private final ObjectMapper json;
    public PmdDockerWorker(@Value("${p10.pmd.enabled:false}") boolean enabled,
            @Value("${p10.pmd.image:}") String image,ObjectMapper json){
        this.enabled=enabled;this.image=image;this.json=json;
    }
    public boolean configured(){
        return enabled && image.matches("^(docker\\.io/)?pmdcode/pmd@sha256:[a-f0-9]{64}$");
    }
    public String image(){return image;}

    public record Readiness(boolean ready,String code,String instruction){}
    public Readiness readiness(){
        if(!enabled)return new Readiness(false,"DISABLED",
            "Enable P10_PMD_ENABLED=true in the backend terminal and restart it.");
        if(!configured())return new Readiness(false,"IMAGE_DIGEST_REQUIRED",
            "P10_PMD_IMAGE must use a pinned pmdcode/pmd SHA-256 reference.");
        try{
            var process=new ProcessBuilder("docker","image","inspect",image)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if(!process.waitFor(6,TimeUnit.SECONDS)){
                process.destroyForcibly();
                return new Readiness(false,"DOCKER_TIMEOUT","Docker Desktop is not responding.");
            }
            if(process.exitValue()!=0)return new Readiness(false,"IMAGE_NOT_AVAILABLE",
                "The pinned PMD image is not available or Docker Desktop is stopped.");
            return new Readiness(true,"READY","PMD Docker prerequisites are available.");
        }catch(IOException unavailable){
            return new Readiness(false,"DOCKER_UNAVAILABLE",
                "Docker CLI is unavailable to the backend process.");
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            return new Readiness(false,"DOCKER_INTERRUPTED",
                "Docker readiness check was interrupted.");
        }
    }
    private static String sandboxUser(Path root)throws IOException{
        try{
            int uid=((Number)Files.getAttribute(root,"unix:uid")).intValue();
            int gid=((Number)Files.getAttribute(root,"unix:gid")).intValue();
            if(uid==0||gid<0)throw new IOException("Refusing root-owned staging source");
            return uid+":"+gid;
        }catch(UnsupportedOperationException|IllegalArgumentException e){
            return "65534:65534"; // Windows Docker Desktop bind-mount mapping
        }
    }

    public Result execute(List<JavaSourceReader.JavaFile> files)throws IOException{
        if(!configured())return fail("FAILED","PMD_NOT_CONFIGURED");
        if(files.isEmpty())return fail("FAILED","NO_JAVA_FILES");
        Path root=Files.createTempDirectory("p10-pmd-");
        String name="p10-pmd-"+UUID.randomUUID().toString().replace("-","");
        try{
            for(var file:files){
                Path child=root.resolve(file.path()).normalize();
                if(!child.startsWith(root)||!file.path().endsWith(".java"))
                    return fail("FAILED","INVALID_FILE_PATH");
                Files.createDirectories(child.getParent());
                Files.writeString(child,file.content(),StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW);
            }
            try(var rules=new ClassPathResource("java-analysis/P10_PMD_DEEP_RULESET.xml").getInputStream()){
                Files.copy(rules,root.resolve("p10-ruleset.xml"));
            }
            var docker=List.of("docker","run","--name",name,"--rm","--pull=never",
                "--network=none","--read-only","--cap-drop=ALL",
                "--security-opt=no-new-privileges","--pids-limit=128",
                "--memory=1024m","--cpus=1","--user="+sandboxUser(root),
                "--tmpfs=/tmp:rw,nosuid,size=64m","--env","HOME=/tmp",
                "--mount","type=bind,source="+root.toAbsolutePath()+",target=/scan,readonly",
                image,"check","-d","/scan","-R",
                "/scan/p10-ruleset.xml",
                "-f","json","--no-fail-on-violation");
            Path output=Files.createTempFile("p10-pmd-output-",".json");
            Path errors=Files.createTempFile("p10-pmd-errors-",".log");
            try{
                Process process=new ProcessBuilder(docker)
                    .redirectOutput(output.toFile()).redirectError(errors.toFile()).start();
                boolean done=process.waitFor(180,TimeUnit.SECONDS);
                if(!done){
                    process.destroyForcibly();
                    cleanupContainer(name);
                    return fail("TIMED_OUT","PMD_WORKER_TIMEOUT");
                }
                if(process.exitValue()!=0)return fail("FAILED","PMD_ENGINE_FAILED");
                if(Files.size(output)>2_000_000)return fail("FAILED","PMD_REPORT_TOO_LARGE");
                var expected=new HashSet<String>();
                files.forEach(file->expected.add(file.path()));
                try{
                    var parsed=PmdReportParser.parse(json,
                        Files.readString(output,StandardCharsets.UTF_8),expected);
                    // PMD JSON versions may omit files without violations; do not claim coverage.
                    return new Result("SUCCEEDED",null,parsed.examinedFiles(),
                        parsed.version(),parsed.signals());
                }catch(IllegalArgumentException ex){
                    return fail("FAILED","PMD_INVALID_REPORT");
                }
            }catch(InterruptedException interrupted){
                Thread.currentThread().interrupt();
                cleanupContainer(name);
                return fail("FAILED","PMD_WORKER_INTERRUPTED");
            }finally{
                Files.deleteIfExists(output);Files.deleteIfExists(errors);
            }
        }finally{
            cleanupContainer(name);
            try(var tree=Files.walk(root)){
                for(var entry:tree.sorted(Comparator.reverseOrder()).toList())
                    Files.deleteIfExists(entry);
            }
        }
    }
    private static void cleanupContainer(String name){
        try{
            var remover=new ProcessBuilder("docker","rm","-f",name)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if(!remover.waitFor(10,TimeUnit.SECONDS))remover.destroyForcibly();
        }catch(IOException e){/* No Docker CLI; already failed closed. */}
        catch(InterruptedException e){Thread.currentThread().interrupt();}
    }
    private static Result fail(String status,String reason){
        return new Result(status,reason,0,"unavailable",List.of());
    }
}
