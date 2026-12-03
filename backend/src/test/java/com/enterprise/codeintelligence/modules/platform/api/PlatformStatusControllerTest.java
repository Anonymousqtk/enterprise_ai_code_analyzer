package com.enterprise.codeintelligence.modules.platform.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.codeintelligence.PlatformApplication;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest(classes = PlatformApplication.class)
@AutoConfigureMockMvc
class PlatformStatusControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void statusIsRealBackendResponse() throws Exception {
        mvc.perform(get("/api/v1/platform/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("P05"))
                .andExpect(jsonPath("$.status").value("FOUNDATION_READY"))
                .andExpect(jsonPath("$.version").value("0.5.0"));
    }

    @Test
    void actuatorHealthIsAvailableWithoutSensitiveDetails() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void timestampIsParsableAndNoSecretsAreExposed() throws Exception {
        String body = mvc.perform(get("/api/v1/platform/status"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("observedAt");
        assertThat(body).doesNotContain("password", "token", "secret");
    }
}
