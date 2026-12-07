package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import tools.jackson.databind.ObjectMapper;

class DependencyCheckDockerWorkerTest {
    @TempDir Path dir;
    @Test void classifiesEngineFailuresWithoutReturningSensitiveLogText() throws Exception {
        Path log = Files.writeString(dir.resolve("stderr.txt"),
            "SQL: database is locked on /private/path with token secret");
        assertThat(DependencyCheckDockerWorker.classifyEngineError(log))
            .isEqualTo("DEPENDENCY_DATABASE_LOCKED");
        Files.writeString(log, "java.lang.OutOfMemoryError: Java heap space");
        assertThat(DependencyCheckDockerWorker.classifyEngineError(log))
            .isEqualTo("DEPENDENCY_ENGINE_OUT_OF_MEMORY");
        Files.writeString(log, "unexpected vendor exception: credential=redacted");
        assertThat(DependencyCheckDockerWorker.classifyEngineError(log)).isNull();
    }

    @Test void isDisabledByDefaultWithoutInvokingDocker(){
        var worker=new DependencyCheckDockerWorker(false,"","",null,new ObjectMapper());
        assertThat(worker.readiness().ready()).isFalse();
        assertThat(worker.readiness().reason()).isEqualTo("DEPENDENCY_WORKER_DISABLED");
    }
    @Test void rejectsUnpinnedOrUnapprovedImagesBeforeDocker(){
        var worker=new DependencyCheckDockerWorker(true,"owasp/dependency-check:latest",
            "",null,new ObjectMapper());
        assertThat(worker.readiness().reason()).isEqualTo("DEPENDENCY_IMAGE_DIGEST_REQUIRED");
    }
    @Test void requiresPreloadedDatabaseDirectory(){
        var worker=new DependencyCheckDockerWorker(true,
            "owasp/dependency-check@sha256:"+"a".repeat(64),"",
            null,new ObjectMapper());
        assertThat(worker.readiness().reason()).isEqualTo("DEPENDENCY_DATABASE_REQUIRED");
    }
}
