package com.enterprise.codeintelligence.modules.plugins.sandbox;

import com.enterprise.codeintelligence.modules.plugins.api.PluginDtos.SandboxStatus;
import com.enterprise.codeintelligence.modules.plugins.infrastructure.PluginRepository.IndexRef;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Executes ONLY a fixed first-party integer-only metadata probe via Docker.
 * No arbitrary plugin commands, host paths, source files, shell or source mounts.
 * This is an opt-in development sandbox, NOT production isolation certification.
 */
@Component
@Profile("rbac")
public class MetadataProbeSandbox {
    private static final String SCRIPT =
        "import sys\n"
        +"a=int(sys.argv[1]); b=int(sys.argv[2])\n"
        +"assert 0<a<=2000 and 0<=b<=100000000\n"
        +"print('ATLAS_P08_OK:%d:%d'%(a,b))";
    private final boolean enabled;
    private final String image;

    public MetadataProbeSandbox(
        @Value("${app.plugins.sandbox.enabled:false}") boolean enabled,
        @Value("${app.plugins.sandbox.image:}") String image){
        this.enabled=enabled;
        this.image=image==null?"":image.trim();
    }

    public SandboxStatus status(){
        return new SandboxStatus(enabled,pinned(),
            "Docker (operator-supplied pinned image, pull disabled)",
            "none; read-only; cap-drop ALL; no mounts",
            "P07 indexed file and line counts ONLY; no source bytes");
    }

    private boolean pinned(){
        return image.matches("[a-z0-9][a-z0-9._/-]{1,150}@sha256:[a-f0-9]{64}");
    }

    public record Outcome(String status,String reason,int durationMs){}
    public Outcome probe(IndexRef input){
        long began=System.nanoTime();
        if(!enabled)return new Outcome("BLOCKED","SANDBOX_DISABLED",0);
        if(!pinned())return new Outcome("BLOCKED","IMAGE_NOT_PINNED",0);
        if(System.getenv("DOCKER_HOST")!=null || System.getenv("DOCKER_CONTEXT")!=null)
            return new Outcome("BLOCKED","DOCKER_ENDPOINT_NOT_DEFAULT",0);
        List<String> args=new ArrayList<>(List.of(
            "docker","run","--pull=never","--rm",
            "--network=none","--read-only","--cap-drop=ALL",
            "--security-opt=no-new-privileges","--pids-limit=32",
            "--memory=96m","--cpus=0.25","--user=65534:65534",
            "--tmpfs=/tmp:rw,noexec,nosuid,size=8m",
            "--entrypoint=python",image,"-I","-S","-c",SCRIPT,
            Integer.toString(input.files()),Integer.toString(input.lines())));
        Process process=null;
        try{
            process=new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
            if(!process.waitFor(15,TimeUnit.SECONDS)){
                process.destroyForcibly();
                return new Outcome("FAILED","SANDBOX_TIMEOUT",elapsed(began));
            }
            byte[] output=process.getInputStream().readNBytes(256);
            String expected="ATLAS_P08_OK:"+input.files()+":"+input.lines();
            if(process.exitValue()!=0)return new Outcome("FAILED","SANDBOX_EXIT",elapsed(began));
            if(!new String(output,StandardCharsets.UTF_8).strip().equals(expected))
                return new Outcome("FAILED","INVALID_SANDBOX_OUTPUT",elapsed(began));
            return new Outcome("PASS","METADATA_PROBE_OK",elapsed(began));
        }catch(IOException error){
            return new Outcome("BLOCKED","DOCKER_NOT_AVAILABLE",elapsed(began));
        }catch(InterruptedException error){
            Thread.currentThread().interrupt();
            if(process!=null)process.destroyForcibly();
            return new Outcome("FAILED","SANDBOX_INTERRUPTED",elapsed(began));
        }
    }
    private static int elapsed(long started){
        return (int)Math.min(60000,(System.nanoTime()-started)/1_000_000);
    }
}
