package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class PmdReportParserTest {
    private final ObjectMapper json=new ObjectMapper();
    @Test void parsesRealisticRuleOutputAndRedactsSourceDescriptions(){
        String raw="""
            {"formatVersion":0,"pmdVersion":"7.29.0","files":[
             {"filename":"/scan/src/Demo.java",
              "violations":[
               {"rule":"AvoidCatchingThrowable","beginline":12,"priority":2,
                "description":"Potential password is abcdeSECRET!"}
              ]}
            ],"processingErrors":[],"configurationErrors":[]}
            """;
        var report=PmdReportParser.parse(json,raw,Set.of("src/Demo.java"));
        assertThat(report.version()).isEqualTo("7.29.0");
        assertThat(report.signals()).hasSize(1);
        assertThat(report.signals().getFirst().rule()).isEqualTo("AvoidCatchingThrowable");
        assertThat(report.signals().getFirst().path()).isEqualTo("src/Demo.java");
        assertThat(report.signals().getFirst().line()).isEqualTo(12);
        assertThat(report.signals().toString()).doesNotContain("abcdeSECRET");
    }
    @Test void failsClosedOnErrorAndUnexpectedPaths(){
        String report="""
            {"pmdVersion":"7.29.0","files":[
              {"filename":"/scan/../secrets.java","violations":[]}
            ]}
            """;
        assertThatThrownBy(()->PmdReportParser.parse(json,report,Set.of("A.java")))
            .isInstanceOf(IllegalArgumentException.class);
        String bad="""
            {"files":[],"processingErrors":[{"message":"bad source"}]}
            """;
        assertThatThrownBy(()->PmdReportParser.parse(json,bad,Set.of()))
            .isInstanceOf(IllegalArgumentException.class);
    }
    @Test void rejectsUnboundedOrMalformedFindings(){
        String bad="""
            {"files":[{"filename":"/scan/A.java","violations":[
              {"rule":"Bad","beginline":0,"priority":10}]}]}
            """;
        assertThatThrownBy(()->PmdReportParser.parse(json,bad,Set.of("A.java")))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
