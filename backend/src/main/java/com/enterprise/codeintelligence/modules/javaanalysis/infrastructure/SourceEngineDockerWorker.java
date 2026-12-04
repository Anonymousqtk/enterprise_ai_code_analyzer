package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.api.SourceEngineDtos.Signal;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.SourceEngineReportParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Source-only container, no build, no network, and no untrusted code execution in API JVM. */
@Component
@Profile("rbac")
public class SourceEngineDockerWorker {
    public record Readiness(boolean ready,String code,String explanation){}
    public record Result(String status,String reason,String version,int evidenceFiles,
                         List<Signal> findings){}
    private final boolean checkstyleEnabled,semgrepEnabled;
    private final String checkstyleImage,semgrepImage,jarPath,jarSha;
    private final ObjectMapper json;
    public SourceEngineDockerWorker(
        @Value("${p10.checkstyle.enabled:false}") boolean checkstyleEnabled,
        @Value("${p10.checkstyle.image:}") String checkstyleImage,
        @Value("${p10.checkstyle.jar:}") String jarPath,
        @Value("${p10.checkstyle.jar-sha256:}") String jarSha,
        @Value("${p10.semgrep.enabled:false}") boolean semgrepEnabled,
        @Value("${p10.semgrep.image:}") String semgrepImage,ObjectMapper json){
        this.checkstyleEnabled=checkstyleEnabled;this.checkstyleImage=checkstyleImage;
        this.jarPath=jarPath;this.jarSha=jarSha;
        this.semgrepEnabled=semgrepEnabled;this.semgrepImage=semgrepImage;this.json=json;
    }
    public String image(String engine){return "checkstyle".equals(engine)?checkstyleImage:semgrepImage;}
    public Readiness readiness(String engine){
        boolean check="checkstyle".equals(engine);
        if(!check&&!"semgrep".equals(engine))
            return new Readiness(false,"UNKNOWN_ENGINE","Unsupported source engine.");
        if(!(check?checkstyleEnabled:semgrepEnabled))
            return new Readiness(false,"DISABLED","Enable P10_"+(check?"CHECKSTYLE":"SEMGREP")+"_ENABLED=true and restart the backend.");
        String image=image(engine);
        String regex=check?
            "^(docker\\.io/library/)?eclipse-temurin@sha256:[a-f0-9]{64}$":
            "^(docker\\.io/)?semgrep/semgrep@sha256:[a-f0-9]{64}$";
        if(!image.matches(regex))
            return new Readiness(false,"IMAGE_DIGEST_REQUIRED",
                "Configure approved, digest-pinned P10_"+(check?"CHECKSTYLE":"SEMGREP")+"_IMAGE.");
        if(check){
            if(!jarSha.matches("[a-f0-9]{64}")||jarPath.isBlank())
                return new Readiness(false,"TRUSTED_JAR_REQUIRED",
                    "Configure Checkstyle all-in-one JAR path and SHA-256.");
            try{
                Path file=Path.of(jarPath);
                if(!Files.isRegularFile(file)||Files.size(file)>30_000_000
                   ||!sha256(Files.readAllBytes(file)).equals(jarSha))
                    return new Readiness(false,"JAR_HASH_MISMATCH",
                        "Trusted Checkstyle JAR missing or its SHA-256 is incorrect.");
            }catch(IOException|RuntimeException e){
                return new Readiness(false,"JAR_UNAVAILABLE","Cannot read trusted Checkstyle JAR.");
            }
        }
        try{
            var process=new ProcessBuilder("docker","image","inspect",image)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if(!process.waitFor(6,TimeUnit.SECONDS)){
                process.destroyForcibly();
                return new Readiness(false,"DOCKER_TIMEOUT","Docker daemon did not respond.");
            }
            if(process.exitValue()!=0)return new Readiness(false,"IMAGE_NOT_LOCAL",
                "Docker Desktop must run and selected image digest must be installed.");
            return new Readiness(true,"READY","Worker configured with pinned local resources.");
        }catch(IOException|InterruptedException e){
            if(e instanceof InterruptedException)Thread.currentThread().interrupt();
            return new Readiness(false,"DOCKER_UNAVAILABLE","Docker CLI inaccessible from backend.");
        }
    }
    public Result execute(String engine,List<JavaSourceReader.JavaFile> source)throws IOException{
        if(!readiness(engine).ready())return fail("FAILED","NOT_READY");
        Path dir=Files.createTempDirectory("p10-"+engine+"-");
        String container="p10-"+engine+"-"+UUID.randomUUID().toString().replace("-","");
        try{
            for(var file:source){
                Path child=dir.resolve(file.path()).normalize();
                if(!child.startsWith(dir)||!file.path().endsWith(".java"))
                    return fail("FAILED","UNSAFE_SOURCE_PATH");
                Files.createDirectories(child.getParent());
                Files.writeString(child,file.content(),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            }
            boolean check="checkstyle".equals(engine);
            if(!check){
                try(var rules=new ClassPathResource("java-analysis/P10_SEMGREP_JAVA_RULES.yml").getInputStream()){
                    Files.copy(rules,dir.resolve("p10-semgrep.yml"));
                }
                // The staging folder contains only attested Java files. Do not let
                // Semgrep's default ignore list silently skip test/build directories.
                Files.writeString(dir.resolve(".semgrepignore"),
                    "# P10 sealed Java snapshot: no implicit path exclusions.\\n",
                    StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            }
            String uid=user(dir);
            List<String> cmd=new ArrayList<>(List.of("docker","run","--rm","--name",container,
                "--pull=never","--network=none","--read-only","--cap-drop=ALL",
                "--security-opt=no-new-privileges","--pids-limit=128",
                "--memory=1024m","--cpus=1","--user="+uid,
                "--tmpfs=/tmp:rw,nosuid,size=128m","--env","HOME=/tmp",
                "--mount","type=bind,source="+dir.toAbsolutePath()+",target=/scan,readonly"));
            if(check)cmd.addAll(List.of("--mount","type=bind,source="+Path.of(jarPath).toAbsolutePath()
                +",target=/tool/checkstyle.jar,readonly"));
            cmd.add(image(engine));
            if(check)cmd.addAll(List.of("java","-jar","/tool/checkstyle.jar","-c",
                "/google_checks.xml","-f","xml","/scan"));
            else cmd.addAll(List.of("semgrep","scan","--config=/scan/p10-semgrep.yml",
                "--json","--metrics=off","--disable-version-check",
                "--no-git-ignore","/scan"));
            return run(cmd,container,engine,source);
        }finally{
            removeContainer(container);
            try(var walk=Files.walk(dir)){
                for(var file:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(file);
            }
        }
    }
    private Result run(List<String> cmd,String container,String engine,
        List<JavaSourceReader.JavaFile> source)throws IOException{
        Path report=Files.createTempFile("p10-engine-",".out");
        Path errors=Files.createTempFile("p10-engine-",".err");
        try{
            Process process=new ProcessBuilder(cmd).redirectOutput(report.toFile())
                .redirectError(errors.toFile()).start();
            if(!process.waitFor(180,TimeUnit.SECONDS)){
                process.destroyForcibly();removeContainer(container);
                return fail("TIMED_OUT","WORKER_TIMEOUT");
            }
            int exit=process.exitValue();
            boolean checkstyle="checkstyle".equals(engine);
            // Unlike Semgrep, Checkstyle returns the number of audit errors (capped at 255).
            // It can append a short audit footer after XML; parse the XML *before* classifying
            // a nonzero Checkstyle exit as an execution failure.
            if(!checkstyle&&exit!=0){
                if(Files.size(report)<=8_000_000){
                    try{
                        SourceEngineReportParser.semgrep(
                            Files.readString(report,StandardCharsets.UTF_8),json,
                            sourcePaths(source));
                    }catch(SourceEngineReportParser.InvalidReport invalid){
                        return fail("FAILED",invalid.code());
                    }catch(RuntimeException invalid){
                        return fail("FAILED","SEMGREP_REPORT_INVALID");
                    }
                }
                return fail("FAILED","SEMGREP_ENGINE_EXIT_"+exit);
            }
            if(Files.size(report)>8_000_000)return fail("FAILED","REPORT_TOO_LARGE");
            Set<String> paths=sourcePaths(source);
            try{
                String body=Files.readString(report,StandardCharsets.UTF_8);
                var parsed=checkstyle?
                    SourceEngineReportParser.checkstyle(body,paths):
                    SourceEngineReportParser.semgrep(body,json,paths);
                if(checkstyle&&!checkstyleExitMatches(exit,parsed.auditErrors()))
                    return fail("FAILED","CHECKSTYLE_EXIT_COUNT_MISMATCH");
                return new Result("SUCCEEDED",null,parsed.version(),
                    parsed.evidenceFiles(),parsed.findings());
            }catch(SourceEngineReportParser.InvalidReport invalid){
                return fail("FAILED",invalid.code());
            }catch(RuntimeException invalid){
                return fail("FAILED",checkstyle?"CHECKSTYLE_REPORT_INVALID":"SEMGREP_REPORT_INVALID");
            }
        }catch(InterruptedException ex){
            Thread.currentThread().interrupt();removeContainer(container);
            return fail("FAILED","WORKER_INTERRUPTED");
        }finally{
            Files.deleteIfExists(report);Files.deleteIfExists(errors);
        }
    }
    private static Set<String> sourcePaths(List<JavaSourceReader.JavaFile> source){
        Set<String> paths=new HashSet<>();
        source.forEach(file->paths.add(file.path()));
        return paths;
    }
    static boolean checkstyleExitMatches(int code,int errors){
        return errors>=0&&code==Math.min(255,errors);
    }
    private static void removeContainer(String name){
        try{
            var process=new ProcessBuilder("docker","rm","-f",name)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if(!process.waitFor(8,TimeUnit.SECONDS))process.destroyForcibly();
        }catch(IOException ignored){}
        catch(InterruptedException ex){Thread.currentThread().interrupt();}
    }
    private static String user(Path dir)throws IOException{
        try{
            int uid=((Number)Files.getAttribute(dir,"unix:uid")).intValue();
            int gid=((Number)Files.getAttribute(dir,"unix:gid")).intValue();
            if(uid==0)throw new IOException("Refusing root staging");
            return uid+":"+gid;
        }catch(UnsupportedOperationException|IllegalArgumentException e){return "65534:65534";}
    }
    private static Result fail(String status,String reason){
        return new Result(status,reason,"unavailable",0,List.of());
    }
    private static String sha256(byte[] bytes){
        try{
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
