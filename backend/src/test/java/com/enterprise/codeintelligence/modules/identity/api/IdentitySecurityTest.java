package com.enterprise.codeintelligence.modules.identity.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.codeintelligence.PlatformApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = PlatformApplication.class)
@AutoConfigureMockMvc
class IdentitySecurityTest {

    @Autowired
    MockMvc mvc;

    @Test
    void unauthenticatedProfileDenied() throws Exception {
        mvc.perform(get("/api/v1/identity/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void securitySensitivePostRequiresCsrfToken() throws Exception {
        mvc.perform(post("/api/v1/identity/logout")).andExpect(status().isForbidden());
    }

    @Test
    void publicStatusRemainsAccessible() throws Exception {
        mvc.perform(get("/api/v1/platform/status"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.phase").value("P05"));
    }

    @Test
    void csrfTokenIsAvailableWithoutLoginAndNotCached() throws Exception {
        mvc.perform(get("/api/v1/identity/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isString())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void noInternalEndpointsAllowedByDefault() throws Exception {
        mvc.perform(get("/api/v1/unknown")).andExpect(status().isUnauthorized());
    }
}
