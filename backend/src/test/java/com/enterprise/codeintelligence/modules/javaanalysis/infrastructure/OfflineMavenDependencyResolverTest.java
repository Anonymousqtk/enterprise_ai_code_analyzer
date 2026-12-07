package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OfflineMavenDependencyResolverTest {
    @TempDir Path dir;

    @Test void noRootPomNeverInvokesDocker() throws Exception {
        Path scan=Files.createDirectory(dir.resolve("scan"));
        Path output=Files.createDirectory(dir.resolve("out"));
        var result=OfflineMavenDependencyResolver.resolve(scan,output,"","" );
        assertThat(result.reason()).isEqualTo("MAVEN_ROOT_POM_REQUIRED");
        assertThat(result.artifacts()).isZero();
    }

    @Test void requiresDigestPinnedImageBeforeRunningContainer() throws Exception {
        Path scan=Files.createDirectory(dir.resolve("scan"));
        Files.writeString(scan.resolve("pom.xml"),"<project/>");
        Path output=Files.createDirectory(dir.resolve("out"));
        var result=OfflineMavenDependencyResolver.resolve(scan,output,"maven:latest","");
        assertThat(result.reason()).isEqualTo("MAVEN_RESOLVER_IMAGE_DIGEST_REQUIRED");
    }

    @Test void missingPreapprovedOfflineCacheFailsClosed() throws Exception {
        Path scan=Files.createDirectory(dir.resolve("scan"));
        Files.writeString(scan.resolve("pom.xml"),"<project/>");
        Path output=Files.createDirectory(dir.resolve("out"));
        var result=OfflineMavenDependencyResolver.resolve(scan,output,
            "maven@sha256:" + "a".repeat(64),"");
        assertThat(result.reason()).isEqualTo("MAVEN_OFFLINE_CACHE_REQUIRED");
    }
}
