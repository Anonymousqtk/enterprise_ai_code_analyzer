package com.enterprise.codeintelligence.modules.explorer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class SourceIndexBuilderTest {
    private byte[] archive(String... paths) throws Exception {
        var out=new ByteArrayOutputStream();
        try(var zip=new ZipOutputStream(out)) {
            for(String path:paths) {
                zip.putNextEntry(new ZipEntry(path));
                zip.write(("import java.util.List;\nclass Example {}\n")
                    .getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    @Test void detectsLanguagesAndImportsFromArchiveWithoutExtraction() throws Exception {
        var payload=archive("demo/src/Main.java","demo/src/App.ts","demo/README.md");
        var index=SourceIndexBuilder.build("ZIP","demo.zip",new ByteArrayInputStream(payload));
        assertThat(index.files()).hasSize(3);
        assertThat(index.files().stream().map(f->f.language()))
            .contains("Java","TypeScript","Markdown");
        var java=index.files().stream().filter(f->f.path().endsWith("Main.java")).findFirst().orElseThrow();
        assertThat(java.symbols()).isEqualTo(1);
        assertThat(java.lines()).isEqualTo(2);
        assertThat(java.dependencies()).anyMatch(d->d.reference().equals("java.util.List"));
    }

    @Test void findsManifestDependenciesAsUnresolvedReferences() throws Exception {
        String pom="<project><dependencies><dependency><groupId>org.slf4j</groupId>"
            +"<artifactId>slf4j-api</artifactId></dependency></dependencies></project>";
        var index=SourceIndexBuilder.build("FILE","pom.xml",
            new ByteArrayInputStream(pom.getBytes(StandardCharsets.UTF_8)));
        assertThat(index.dependencyCount()).isEqualTo(1);
        assertThat(index.files().getFirst().dependencies().getFirst().reference())
            .isEqualTo("org.slf4j:slf4j-api");
    }

    @Test void unsafeArchiveEntryRejectedEvenIfLegacySourceWasNeverGuarded() throws Exception {
        byte[] zip=archive("../secrets.txt");
        assertThatThrownBy(()->SourceIndexBuilder.build("ZIP","source.zip",
            new ByteArrayInputStream(zip))).isInstanceOf(ResponseStatusException.class);
    }

    @Test void extensionClassificationIsDeterministic() {
        assertThat(SourceLanguageCatalog.detect("src/Example.java")).isEqualTo("Java");
        assertThat(SourceLanguageCatalog.detect("src/Index.TSX")).isEqualTo("TypeScript");
        assertThat(SourceLanguageCatalog.detect("src/app.py")).isEqualTo("Python");
        assertThat(SourceLanguageCatalog.detect("scripts/query.sql")).isEqualTo("SQL");
        assertThat(SourceLanguageCatalog.detect("image.png")).isEqualTo("Other");
    }
}
