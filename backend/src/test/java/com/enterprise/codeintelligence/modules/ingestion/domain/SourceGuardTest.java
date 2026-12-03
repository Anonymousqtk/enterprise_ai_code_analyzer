package com.enterprise.codeintelligence.modules.ingestion.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.io.ByteArrayOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class SourceGuardTest {
    private byte[] zip(String... names) throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(bytes)) {
            for(String name:names) {
                out.putNextEntry(new ZipEntry(name));
                out.write("public class Main {}".getBytes());
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
    @Test void windowsStyleZipWithDirectoryEntriesIsAccepted() throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(bytes)) {
            out.putNextEntry(new ZipEntry("sample-project/"));
            out.closeEntry();
            out.putNextEntry(new ZipEntry("sample-project/src/"));
            out.closeEntry();
            out.putNextEntry(new ZipEntry("sample-project/src/Main.java"));
            out.write("class Main {}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.closeEntry();
        }
        assertThat(SourceGuard.checkZip(bytes.toByteArray())).isEqualTo(3);
    }

    @Test void zippedProjectWithMoreThanTwoMegabytesIsAccepted() throws Exception {
        java.util.Random random=new java.util.Random(42);
        byte[] payload=new byte[3*1024*1024];
        random.nextBytes(payload);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(bytes)) {
            out.putNextEntry(new ZipEntry("project/src/test.bin"));
            out.write(payload);out.closeEntry();
        }
        assertThat(bytes.size()).isGreaterThan(2*1024*1024);
        assertThat(SourceGuard.checkZip(bytes.toByteArray())).isEqualTo(1);
    }
    @Test void validZipCountsEntries() throws Exception {
        assertThat(SourceGuard.checkZip(zip("src/Main.java","readme.md"))).isEqualTo(2);
    }
    @Test void traversalAndAbsolutePathsRejected() throws Exception {
        for(String unsafe:new String[]{"../secret.txt","repo/../../secret","/etc/passwd",
                "C:/private.txt","repo/.git/config","src\\pwn.java"}) {
            assertThatThrownBy(()->SourceGuard.checkZip(zip(unsafe)))
                .as("Unsafe name: "+unsafe)
                .isInstanceOf(ResponseStatusException.class);
        }
    }
    @Test void zipBombAndExcessEntriesRejected() throws Exception {
        byte[] repeated=new byte[101*1024*1024];
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(bytes)) {
            out.putNextEntry(new ZipEntry("huge.txt"));
            out.write(repeated);out.closeEntry();
        }
        assertThatThrownBy(()->SourceGuard.checkZip(bytes.toByteArray()))
            .isInstanceOf(ResponseStatusException.class);
        String[] paths=new String[2001];
        for(int i=0;i<paths.length;i++)paths[i]="src/P"+i+".java";
        assertThatThrownBy(()->SourceGuard.checkZip(zip(paths)))
            .isInstanceOf(ResponseStatusException.class);
    }
    @Test void duplicateCaseInsensitivePathsRejected() throws Exception {
        assertThatThrownBy(()->SourceGuard.checkZip(zip("A.java","a.java")))
            .isInstanceOf(ResponseStatusException.class);
    }
    @Test void invalidFileAndBinaryRejected() {
        assertThatThrownBy(()->SourceGuard.checkFile("../secret.txt","hi".getBytes()))
            .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(()->SourceGuard.checkFile("src.java",new byte[]{1,0,2}))
            .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(()->SourceGuard.checkFile("src.java",new byte[20971521]))
            .isInstanceOf(ResponseStatusException.class);
    }
}
