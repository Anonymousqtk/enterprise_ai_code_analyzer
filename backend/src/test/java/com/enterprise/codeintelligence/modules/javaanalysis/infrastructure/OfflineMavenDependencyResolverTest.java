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

    @Test void selectsUniqueNestedRootPom() throws Exception {
        Path scan=Files.createDirectory(dir.resolve("project"));
        Path backend=Files.createDirectory(scan.resolve("backend"));
        Path pom=Files.writeString(backend.resolve("pom.xml"),"<project/>");
        assertThat(OfflineMavenDependencyResolver.findPom(scan)).isEqualTo(pom);
    }

    @Test void refusesAmbiguousSiblingPomFiles() throws Exception {
        Path scan=Files.createDirectory(dir.resolve("project"));
        Files.createDirectories(scan.resolve("serviceA"));
        Files.createDirectories(scan.resolve("serviceB"));
        Files.writeString(scan.resolve("serviceA/pom.xml"),"<project/>");
        Files.writeString(scan.resolve("serviceB/pom.xml"),"<project/>");
        assertThat(OfflineMavenDependencyResolver.findPom(scan)).isNull();
    }

    @Test void classifiesOfflineFailuresWithoutRevealingDependencyNames() {
        assertThat(OfflineMavenDependencyResolver.classifyFailure(
            "Non-resolvable parent POM for example:parent")).isEqualTo("MAVEN_PARENT_POM_MISSING");
        assertThat(OfflineMavenDependencyResolver.classifyFailure(
            "Plugin org.apache.maven.plugins:maven-dependency-plugin has not been downloaded"))
            .isEqualTo("MAVEN_OFFLINE_PLUGIN_MISSING");
        assertThat(OfflineMavenDependencyResolver.classifyFailure(
            "Artifact has not been downloaded from it before"))
            .isEqualTo("MAVEN_OFFLINE_DEPENDENCY_MISSING");
        assertThat(OfflineMavenDependencyResolver.classifyFailure(
            "java.nio.file.AccessDeniedException: /m2"))
            .isEqualTo("MAVEN_CACHE_PERMISSION_DENIED");
        assertThat(OfflineMavenDependencyResolver.classifyFailure(
            "Non-parseable POM"))
            .isEqualTo("MAVEN_INVALID_POM");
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
