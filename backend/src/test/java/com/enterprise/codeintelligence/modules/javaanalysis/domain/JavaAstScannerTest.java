package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class JavaAstScannerTest {
    private static Map<String,Boolean> all(){
        return JavaAstScanner.RULES.stream().collect(Collectors.toMap(r->r,r->true));
    }
    @Test void findsFiveDifferentSignalsWithRealAstLines(){
        String source="""
            import java.util.List;
            import java.io.FileInputStream;
            class Demo {
                String password = "secret-value-123";
                String query(String input) {
                    String sql = "select * from users where id=" + input;
                    return sql;
                }
                void open() throws Exception {
                    FileInputStream stream = new FileInputStream("test.txt");
                    System.out.println(stream.available());
                }
                void many(boolean a) {
                    if(a){} if(a){} if(a){} if(a){} if(a){}
                    if(a){} if(a){} if(a){} if(a){} if(a){}
                }
            }
            """;
        var found=JavaAstScanner.scan("Demo.java",source,all());
        assertThat(found).extracting(JavaHeuristicScanner.Finding::ruleCode)
            .contains("JAVA_UNUSED_IMPORT","JAVA_SQL_CONCAT","JAVA_HARDCODED_SECRET",
                "JAVA_COMPLEX_METHOD","JAVA_RESOURCE_LEAK");
        assertThat(found).allSatisfy(f->assertThat(f.line()).isPositive());
        assertThat(found.toString()).doesNotContain("secret-value-123");
    }
    @Test void doesNotFlagCommentStringsOrManagedResources(){
        String source="""
            import java.io.FileInputStream;
            class Clean {
                // String password = "secret-value-123";
                void read() throws Exception {
                    try (FileInputStream input = new FileInputStream("test.txt")) {
                        System.out.println(input.available());
                    }
                }
            }
            """;
        var found=JavaAstScanner.scan("Clean.java",source,all());
        assertThat(found).extracting(JavaHeuristicScanner.Finding::ruleCode)
            .doesNotContain("JAVA_HARDCODED_SECRET","JAVA_RESOURCE_LEAK");
    }
    @Test void parseFailureMustBeVisibleAsIncompleteRatherThanSuccess(){
        assertThatThrownBy(()->JavaAstScanner.scan("Invalid.java",
            "class Broken { void foo( { }",all()))
            .isInstanceOf(JavaAstScanner.ParseFailure.class);
    }
    @Test void disabledRulesNeverEmitFindings(){
        assertThat(JavaAstScanner.scan("A.java",
            "class A { String password = \"not-a-real-pass\"; }",
            Map.of("JAVA_HARDCODED_SECRET",false))).isEmpty();
    }
    @Test void staticSqlLiteralConcatenationDoesNotClaimDynamicInjection(){
        var result=JavaAstScanner.scan("A.java",
            "class A { String sql = \"select \" + \"id from table\"; }",all());
        assertThat(result).extracting(JavaHeuristicScanner.Finding::ruleCode)
            .doesNotContain("JAVA_SQL_CONCAT");
    }
}
