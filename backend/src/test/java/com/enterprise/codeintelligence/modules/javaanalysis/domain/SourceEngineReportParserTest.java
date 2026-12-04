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
    @Test void checkstyleCliSupportsFooterAndMultipleAuditErrors(){
        var report=SourceEngineReportParser.checkstyle("""
          <?xml version="1.0" encoding="UTF-8"?>
          <checkstyle version="14.5.0">
            <file name="/scan/src/A.java">
              <error line="2" severity="error" message="first" source="com.example.FirstCheck"/>
              <error line="3" severity="error" message="second" source="com.example.SecondCheck"/>
              <error line="4" severity="error" message="third" source="com.example.ThirdCheck"/>
            </file>
          </checkstyle>
          Checkstyle ends with 3 errors.
          """,FILES);
        assertThat(report.auditErrors()).isEqualTo(3);
        assertThat(report.findings()).hasSize(3);
        assertThat(report.evidenceFiles()).isEqualTo(1);
    }
    @Test void checkstyleRejectsUnrecognizedCliOutputAndErrorCountMismatch(){
        assertThatThrownBy(()->SourceEngineReportParser.checkstyle("""
          <checkstyle version="14.5.0">
            <file name="/scan/src/A.java"><error line="3" severity="error" source="p.TestCheck"/></file>
          </checkstyle>
          Fatal: not a valid audit footer
          """,FILES))
          .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
          .hasMessage("CHECKSTYLE_UNEXPECTED_STDOUT");
        assertThatThrownBy(()->SourceEngineReportParser.checkstyle("""
          <checkstyle version="14.5.0">
            <file name="/scan/src/A.java"><error line="3" severity="error" source="p.TestCheck"/></file>
          </checkstyle>
          Checkstyle ends with 2 errors.
          """,FILES))
          .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
          .hasMessage("CHECKSTYLE_ERROR_COUNT_MISMATCH");
    }
    @Test void checkstyleSupportsMoreThanFiveHundredViolationsWithoutDroppingFindings(){
        var xml=new StringBuilder("<checkstyle version=\"14.5.0\"><file name=\"/scan/src/A.java\">");
        for(int i=1;i<=620;i++)
            xml.append("<error line=\"").append(i)
                .append("\" severity=\"warning\" source=\"p.TestCheck\"/>");
        xml.append("</file></checkstyle>");
        var parsed=SourceEngineReportParser.checkstyle(xml.toString(),FILES);
        assertThat(parsed.findings()).hasSize(620);
        assertThat(parsed.auditErrors()).isZero();
    }
    @Test void semgrepNormalizesAndRedacts(){
        var report=SourceEngineReportParser.semgrep("""
          {"paths":{"scanned":["/scan/src/A.java"]},"version":"1.185.0","errors":[],"results":[{"check_id":"p10.java.sqli",
          "path":"/scan/src/A.java","start":{"line":11},
          "extra":{"severity":"ERROR","message":"sensitive-value"}}]}
          """,new ObjectMapper(),FILES);
        assertThat(report.findings()).hasSize(1);
        assertThat(report.findings().getFirst().priority()).isEqualTo(2);
        assertThat(report.findings().toString()).doesNotContain("sensitive-value");
    }
    @Test void semgrepHasStableFailureReasons(){
        assertThatThrownBy(()->SourceEngineReportParser.semgrep(
            "not-json",new ObjectMapper(),FILES))
            .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
            .hasMessage("SEMGREP_JSON_MALFORMED");
        assertThatThrownBy(()->SourceEngineReportParser.semgrep(
            "{\"results\":[]}",new ObjectMapper(),FILES))
            .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
            .hasMessage("SEMGREP_SCHEMA_INVALID");
        assertThatThrownBy(()->SourceEngineReportParser.semgrep(
            "{\"results\":[],\"errors\":[{\"message\":\"secret must not leak\"}]}",
            new ObjectMapper(),FILES))
            .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
            .hasMessage("SEMGREP_SCAN_ERRORS");
    }
    @Test void semgrepAttestsScannedFilesEvenWithZeroFindings(){
        var report=SourceEngineReportParser.semgrep("""
          {"version":"1.185.0","results":[],"errors":[],
          "paths":{"scanned":["/scan/src/A.java"],"skipped":[]}}
          """,new ObjectMapper(),FILES);
        assertThat(report.evidenceFiles()).isEqualTo(1);
        assertThat(report.findings()).isEmpty();
        assertThat(report.version()).isEqualTo("1.185.0");
    }
    @Test void semgrepFailsClosedOnMissingOrPartialCoverage(){
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
          {"results":[],"errors":[]}
          """,new ObjectMapper(),FILES))
          .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
          .hasMessage("SEMGREP_COVERAGE_MISSING");
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
          {"results":[],"errors":[],"paths":{"scanned":[]}}
          """,new ObjectMapper(),FILES))
          .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
          .hasMessage("SEMGREP_COVERAGE_INCOMPLETE");
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
          {"results":[],"errors":[],"paths":{"scanned":["/scan/unknown.java"]}}
          """,new ObjectMapper(),FILES))
          .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
          .hasMessage("REPORT_UNKNOWN_FILE");
    }
    @Test void checkstyleInvalidFindingGetsSpecificReason(){
        assertThatThrownBy(()->SourceEngineReportParser.checkstyle("""
            <checkstyle version="14"><file name="/scan/src/A.java">
              <error line="-1" severity="error" source="p.InvalidCheck"/>
            </file></checkstyle>
            """,FILES))
            .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
            .hasMessage("CHECKSTYLE_LINE_INVALID");
    }
    @Test void checkstyleRetainsFileLevelFindingWithoutInventingLine(){
        var report=SourceEngineReportParser.checkstyle("""
          <checkstyle version="14.5.0"><file name="/scan/src/A.java">
            <error severity="error" source="com.example.FileRule"/>
            <error line="4" severity="error" source="com.example.LineRule"/>
          </file></checkstyle>
          Checkstyle ends with 2 errors.
          """,FILES);
        assertThat(report.auditErrors()).isEqualTo(2);
        assertThat(report.findings()).hasSize(2);
        assertThat(report.findings().getFirst().line()).isZero();
        assertThat(report.findings().getFirst().kind()).isEqualTo("CHECKSTYLE_FILE");
        assertThat(report.findings().get(1).line()).isEqualTo(4);
    }
    @Test void semgrepStillRejectsMissingLine(){
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
            {"paths":{"scanned":["/scan/src/A.java"]},"results":[{"check_id":"p10.java.rule","path":"/scan/src/A.java",
             "start":{},"extra":{}}],"errors":[]}
            """,new ObjectMapper(),FILES))
            .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
            .hasMessage("SEMGREP_LINE_INVALID");
    }
    @Test void checkstyleRetainsPrintablePluginRuleName(){
        var report=SourceEngineReportParser.checkstyle("""
          <checkstyle version="14.5.0"><file name="/scan/src/A.java">
            <error line="7" severity="warning" source="plugin.Custom#Rule"/>
          </file></checkstyle>
          """,FILES);
        assertThat(report.findings()).hasSize(1);
        assertThat(report.findings().getFirst().rule()).isEqualTo("Custom#Rule");
        assertThat(report.findings().getFirst().line()).isEqualTo(7);
    }
    @Test void checkstyleRejectsControlCharactersInRuleName(){
        assertThatThrownBy(()->SourceEngineReportParser.checkstyle("""
          <checkstyle version="14.5.0"><file name="/scan/src/A.java">
            <error line="3" severity="error" source="p.Bad&#10;Rule"/>
          </file></checkstyle>
          """,FILES))
          .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
          .hasMessage("CHECKSTYLE_RULE_INVALID");
    }
    @Test void checkstyleRejectsInvalidRuleSeparatelyFromFileLocation(){
        assertThatThrownBy(()->SourceEngineReportParser.checkstyle("""
            <checkstyle version="14"><file name="/scan/src/A.java">
              <error line="3" severity="error" source="bad rule!"/>
            </file></checkstyle>
            """,FILES))
            .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
            .hasMessage("CHECKSTYLE_RULE_INVALID");
    }
    @Test void semgrepRejectsInvalidRuleWithoutExposingRawFinding(){
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
            {"paths":{"scanned":["/scan/src/A.java"]},"errors":[],"results":[{"check_id":"bad rule!","path":"/scan/src/A.java",
            "start":{"line":3},"extra":{"severity":"ERROR","message":"secret"}}]}
            """,new ObjectMapper(),FILES))
            .isInstanceOf(SourceEngineReportParser.InvalidReport.class)
            .hasMessage("SEMGREP_RULE_INVALID");
    }
    @Test void semgrepRejectsErrorOrUnrecognizedFile(){
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
          {"errors":[{"message":"parse error"}],"results":[]}
          """,new ObjectMapper(),FILES)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->SourceEngineReportParser.semgrep("""
          {"paths":{"scanned":["/scan/src/A.java"]},"errors":[],"results":[{"check_id":"p10.java.sqli",
          "path":"/scan/secret.java","start":{"line":1}}]}
          """,new ObjectMapper(),FILES)).isInstanceOf(IllegalArgumentException.class);
    }
}
