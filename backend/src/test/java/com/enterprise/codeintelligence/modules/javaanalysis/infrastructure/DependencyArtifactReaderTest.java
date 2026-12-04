package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DependencyArtifactReaderTest {
    @Test void stagesOnlyDependencyEvidenceNotExecutableJavaSource(){
        assertThat(DependencyArtifactReader.eligible("pom.xml")).isTrue();
        assertThat(DependencyArtifactReader.eligible("service/pom.xml")).isTrue();
        assertThat(DependencyArtifactReader.eligible("lib/dependency.jar")).isTrue();
        assertThat(DependencyArtifactReader.eligible("build.gradle.kts")).isTrue();
        assertThat(DependencyArtifactReader.eligible("gradle.lockfile")).isTrue();
        assertThat(DependencyArtifactReader.eligible("src/A.java")).isFalse();
        assertThat(DependencyArtifactReader.eligible(".env")).isFalse();
    }
}
