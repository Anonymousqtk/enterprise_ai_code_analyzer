package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JavaHeuristicScannerTest {
    @Test void reportsScopedSignalsWithoutLeakingSecretValues(){
        var source="""
            import java.util.List;
            class Sample {
                String password = "keep-this-secret";
                String sql = "select * from users where id=" + input;
            }
            """;
        var found=JavaHeuristicScanner.scan("Sample.java",source,
            Map.of("JAVA_UNUSED_IMPORT",true,"JAVA_HARDCODED_SECRET",true,
                   "JAVA_SQL_CONCAT",true));
        assertThat(found).extracting(JavaHeuristicScanner.Finding::ruleCode)
            .containsExactlyInAnyOrder("JAVA_UNUSED_IMPORT","JAVA_HARDCODED_SECRET",
                                        "JAVA_SQL_CONCAT");
        assertThat(found.toString()).doesNotContain("keep-this-secret");
        assertThat(found).allSatisfy(f->assertThat(f.line()).isPositive());
    }
    @Test void disabledRulesProduceNoFindingsAndCommentsIgnored(){
        var source="// String password = \"credential123\";\n"
            +"class A { String password = \"actualPassword\"; }";
        assertThat(JavaHeuristicScanner.scan("A.java",source,
            Map.of("JAVA_HARDCODED_SECRET",false))).isEmpty();
    }
}
