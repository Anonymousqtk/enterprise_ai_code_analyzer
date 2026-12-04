package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class SonarQubeReportClientTest {
    private static final String SHA="a".repeat(64);
    private static SonarQubeReportClient client(String url,String token,String sha){
        return new SonarQubeReportClient(url,token,"approved-project",sha,new ObjectMapper());
    }
    @Test void requiresExplicitUrlTokenAndSourceBinding(){
        assertThat(client("", "token", SHA).configured()).isFalse();
        assertThat(client("https://sonar.example.org","",SHA).configured()).isFalse();
        assertThat(client("https://sonar.example.org","token","").configured()).isFalse();
        assertThat(client("https://sonar.example.org","token",SHA).configured()).isTrue();
    }
    @Test void rejectsUserinfoRedirectLikePathAndUnsafeHttp(){
        assertThat(client("http://external.example.org","token",SHA).configured()).isFalse();
        assertThat(client("https://a.example/path","token",SHA).configured()).isFalse();
        assertThat(client("https://user:password@a.example","token",SHA).configured()).isFalse();
        assertThat(client("http://localhost:9000","token",SHA).configured()).isTrue();
    }
    @Test void remoteEvidenceCannotBeBoundToDifferentSnapshot(){
        assertThat(client("https://sonar.example.org","token",SHA)
            .matchesSnapshot("b".repeat(64))).isFalse();
    }
}
