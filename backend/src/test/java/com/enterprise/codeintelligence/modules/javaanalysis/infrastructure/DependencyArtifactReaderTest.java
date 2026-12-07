package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.*;
import java.util.zip.*;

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
    @TempDir Path dir;
    private static byte[] archive(String name)throws IOException{
        var stream=new ByteArrayOutputStream();
        try(var zip=new ZipOutputStream(stream)){
            zip.putNextEntry(new ZipEntry(name));
            zip.write("sample".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return stream.toByteArray();
    }
    @Test void stagesKnownManifestButNeverExecutesJavaCode()throws IOException{
        var result=DependencyArtifactReader.fromZip(archive("module/pom.xml"),dir);
        assertThat(result.artifacts()).isZero();
        assertThat(result.manifests()).isEqualTo(1);
        assertThat(Files.readString(dir.resolve("module/pom.xml"))).isEqualTo("sample");
    }
    @Test void stagesResolvedJarButNotOnlyItsPom()throws IOException{
        var result=DependencyArtifactReader.fromZip(archive("target/dependency/log4j-core.jar"),dir);
        assertThat(result.artifacts()).isEqualTo(1);
        assertThat(result.manifests()).isZero();
        assertThat(Files.exists(dir.resolve("target/dependency/log4j-core.jar"))).isTrue();
    }
    @Test void rejectsPathTraversalBeforeCreatingFile()throws IOException{
        assertThatThrownBy(()->DependencyArtifactReader.fromZip(
            archive("../outside.jar"),dir))
            .isInstanceOf(IOException.class).hasMessage("UNSAFE_ARCHIVE_PATH");
        assertThat(Files.exists(dir.getParent().resolve("outside.jar"))).isFalse();
    }
    @Test void JavaOnlySnapshotHasNoDependencyArtifacts()throws IOException{
        var result=DependencyArtifactReader.fromZip(archive("src/main/A.java"),dir);
        assertThat(result.artifacts()).isZero();
        assertThat(Files.exists(dir.resolve("src/main/A.java"))).isFalse();
    }

}
