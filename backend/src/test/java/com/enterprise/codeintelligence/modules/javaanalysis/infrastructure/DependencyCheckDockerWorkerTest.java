package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class DependencyCheckDockerWorkerTest {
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
