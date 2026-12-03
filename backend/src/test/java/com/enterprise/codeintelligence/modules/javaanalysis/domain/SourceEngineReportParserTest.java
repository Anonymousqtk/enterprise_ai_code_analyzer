package com.enterprise.codeintelligence.modules.javaanalysis.domain;
import static org.assertj.core.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class SourceEngineReportParserTest {
    private static final Set<String> FILES=Set.of("src/A.java");
    @Test void checkstyleReportProvidesLineWithoutPersistingSnippet(){
        var report=SourceEngineReportParser.checkstyle("""
          <?xml version="1.0"?>
          <checkstyle version="14.5.0">
            <file name="/scan/src/A.java">
              <error line="4" severity="warning"
                message="credential abc-secret" source="com.puppycrawl.tools.checkstyle.checks.naming.ConstantNameCheck"/>
            </file>
          </checkstyle>
          """,FILES);
        assertThat(report.findings()).hasSize(1);
        assertThat(report.findings().getFirst().rule()).isEqualTo("ConstantNameCheck");
        assertThat(report.findings().toString()).doesNotContain("abc-secret");
        assertThat(report.evidenceFiles()).isEqualTo(1);
    }
    @Test void checkstyleRefusesEntityExpansion(){
        assertThatThrownBy(()->SourceEngineReportParser.checkstyle("""
          <!DOCTYPE checkstyle [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
          <checkstyle version="14"><file name="/scan/src/A.java">&xxe;</file></checkstyle>
          """,FILES)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void semgrepNormalizesAndRedacts(){
        var report=SourceEngineReportParser.semgrep("""
          {"errors":[],"results":[{"check_id":"p10.java.sqli",
          "path":"/scan/src/A.java","start":{"line":11},
          "extra":{"severity":"ERROR","message":"sensitive-value"}}]}
          """,new ObjectMapper(),FILES);
        assertThat(report.findings()).hasSize(1);
        assertThat(report.findings().getFirst().priority()).isEqualTo(2);
        assertThat(report.findings().toString()).doesNotContain("sensitive-value");
    }
    @Test void semgrepRejectsErrorOrUnrecognizedFile(){
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
          {"errors":[{"message":"parse error"}],"results":[]}
          """,new ObjectMapper(),FILES)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
          {"errors":[],"results":[{"check_id":"p10.java.sqli",
          "path":"/scan/secret.java","start":{"line":1}}]}
          """,new ObjectMapper(),FILES)).isInstanceOf(IllegalArgumentException.class);
    }
}
