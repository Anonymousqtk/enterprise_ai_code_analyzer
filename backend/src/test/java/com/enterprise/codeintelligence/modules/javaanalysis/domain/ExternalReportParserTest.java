package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ExternalReportParserTest {
    private final ObjectMapper json=new ObjectMapper();

    @Test void dependencyCheckNormalizesCveWithoutLeakingDescriptions(){
        var issues=ExternalReportParser.dependencyCheck("""
          {"reportSchema":"1.1","dependencies":[{"fileName":"example.jar",
          "vulnerabilities":[{"name":"CVE-2026-12345","severity":"HIGH",
          "description":"internal source secret"}]}]}
          """,json);
        assertThat(issues).hasSize(1);
        assertThat(issues.getFirst().rule()).isEqualTo("CVE-2026-12345");
        assertThat(issues.toString()).doesNotContain("internal source secret");
    }
    @Test void dependencyCheckRequiresDependenciesArray(){
        assertThatThrownBy(()->ExternalReportParser.dependencyCheck(
            "{\"dependencies\":{}}",json)).isInstanceOf(IllegalArgumentException.class)
            .hasMessage("DEPENDENCY_REPORT_INVALID");
    }
    @Test void sonarIssuesAreBoundedAndRequireIssueIdentity()throws Exception{
        var issues=ExternalReportParser.sonarIssues(json.readTree("""
          {"total":1,"issues":[{"rule":"java:S100","component":"key:src/A.java",
          "severity":"MAJOR","message":"secret source snippet"}]}
          """));
        assertThat(issues).hasSize(1);
        assertThat(issues.getFirst().rule()).isEqualTo("java:S100");
        assertThat(issues.toString()).doesNotContain("secret source snippet");
    }
    @Test void sonarRejectsMissingPaginationEvidence()throws Exception{
        assertThatThrownBy(()->ExternalReportParser.sonarIssues(
            json.readTree("{\"issues\":[]}")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("SONAR_REPORT_INVALID");
    }
}
