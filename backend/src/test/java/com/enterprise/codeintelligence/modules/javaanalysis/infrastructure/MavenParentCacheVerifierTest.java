package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenParentCacheVerifierTest {
    @TempDir Path dir;

    private Path pom(String text) throws Exception {
        return Files.writeString(dir.resolve("pom.xml"), text);
    }

    @Test void missingExternalParentIsDetectedBeforeMaven() throws Exception {
        Path cache = Files.createDirectory(dir.resolve("cache"));
        Path project = pom("<project><parent><groupId>org.springframework.boot</groupId>"
            + "<artifactId>spring-boot-starter-parent</artifactId>"
            + "<version>4.0.10</version><relativePath/></parent></project>");
        assertThat(MavenParentCacheVerifier.check(project, cache))
            .isEqualTo("MAVEN_PARENT_CACHE_MISSING");

        Path parent = cache.resolve(
            "org/springframework/boot/spring-boot-starter-parent/4.0.10/"
            + "spring-boot-starter-parent-4.0.10.pom");
        Files.createDirectories(parent.getParent());
        Files.writeString(parent, "<project/>");
        assertThat(MavenParentCacheVerifier.check(project, cache)).isNull();
    }

    @Test void nonExternalParentIsNotAssumedMissing() throws Exception {
        Path cache = Files.createDirectory(dir.resolve("cache"));
        Path project = pom("<project><parent><groupId>x</groupId>"
            + "<artifactId>y</artifactId><version>1</version>"
            + "<relativePath>../parent/pom.xml</relativePath></parent></project>");
        assertThat(MavenParentCacheVerifier.check(project, cache)).isNull();
    }

    @Test void dtdAndEntityExpansionCannotReadLocalFiles() throws Exception {
        Path cache = Files.createDirectory(dir.resolve("cache"));
        Path project = pom("<!DOCTYPE project [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>"
            + "<project><parent><groupId>&x;</groupId>"
            + "<artifactId>example</artifactId><version>1</version><relativePath/></parent></project>");
        assertThat(MavenParentCacheVerifier.check(project, cache)).isEqualTo("MAVEN_PARENT_POM_INVALID");
    }
}
