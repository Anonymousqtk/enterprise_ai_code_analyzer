package com.enterprise.codeintelligence.modules.policy.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.enterprise.codeintelligence.PlatformApplication;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(classes=PlatformApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("rbac")
@Import(PolicyIntegrationTest.IsolatedSecurity.class)
@Testcontainers
@Transactional
class PolicyIntegrationTest {
    private static final String ISSUER="http://127.0.0.1:8180/realms/atlas-dev";
    @Container static PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:17-alpine");
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",postgres::getJdbcUrl);
        registry.add("spring.datasource.username",postgres::getUsername);
        registry.add("spring.datasource.password",postgres::getPassword);
    }
    @TestConfiguration
    static class IsolatedSecurity {
        @Bean @Order(0)
        SecurityFilterChain policyTestChain(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/v1/organizations/**")
                .exceptionHandling(ex->ex.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(a->a.anyRequest().authenticated()).build();
        }
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    UUID org,project,foreign;
    @BeforeEach void setup(){
        org=UUID.randomUUID();project=UUID.randomUUID();foreign=UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)",org,"Policy Org");
        jdbc.update("insert into iam_organization(id,name) values (?,?)",foreign,"Other Org");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",project,org,"Project");
        for(String sub:new String[]{"owner","viewer","outsider"})
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)",ISSUER,sub);
        grant("owner","ORG_OWNER",null);
        grant("viewer","VIEWER",project);
    }
    private void grant(String who,String role,UUID scope){
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,project_id,role_id)
            select p.id,?,?,r.id from iam_principal p cross join iam_role r
            where p.issuer=? and p.subject=? and r.code=?
            """,org,scope,ISSUER,who,role);
    }
    private org.springframework.test.web.servlet.request.RequestPostProcessor actor(String sub){
        return jwt().jwt(token->token.issuer(ISSUER).subject(sub));
    }
    private String base(UUID o){
        return "/api/v1/organizations/"+o+"/projects/"+project+"/policies";
    }
    private String body(String name){
        return """
            {"name":"%s","rules":[
            {"ruleCode":"JAVA_UNUSED_IMPORT","enabled":true,"severity":"LOW"},
            {"ruleCode":"JAVA_COMPLEX_METHOD","enabled":true,"severity":"MEDIUM"},
            {"ruleCode":"JAVA_SQL_CONCAT","enabled":true,"severity":"HIGH"},
            {"ruleCode":"JAVA_HARDCODED_SECRET","enabled":true,"severity":"HIGH"},
            {"ruleCode":"JAVA_RESOURCE_LEAK","enabled":true,"severity":"MEDIUM"}]}
            """.formatted(name);
    }
    @Test void catalogIsProjectScopedAndReadsAreAuthorized() throws Exception {
        mvc.perform(get(base(org)+"/rules").with(actor("viewer")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5));
        mvc.perform(get(base(foreign)+"/rules").with(actor("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(get(base(org)+"/rules")).andExpect(status().isUnauthorized());
    }
    @Test void viewerCannotWriteAndBadRuleIsRejected() throws Exception {
        mvc.perform(post(base(org)+"/profiles").with(actor("viewer")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body("Secure")))
            .andExpect(status().isForbidden());
        mvc.perform(post(base(org)+"/profiles").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Secure","rules":[{"ruleCode":"UNKNOWN","enabled":true,"severity":"HIGH"}]}
                """)).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from policy_profile",Integer.class)).isZero();
    }
    @Test void ownerCreatesAndVersionsImmutablePolicy() throws Exception {
        String response=mvc.perform(post(base(org)+"/profiles").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body("Secure")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.currentVersion").value(1))
            .andReturn().getResponse().getContentAsString();
        UUID id=UUID.fromString(new tools.jackson.databind.ObjectMapper()
            .readTree(response).get("id").asText());
        mvc.perform(put(base(org)+"/profiles/"+id).with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("""
                {"expectedVersion":1,"rules":[
                {"ruleCode":"JAVA_UNUSED_IMPORT","enabled":false,"severity":"INFO"},
                {"ruleCode":"JAVA_COMPLEX_METHOD","enabled":true,"severity":"MEDIUM"},
                {"ruleCode":"JAVA_SQL_CONCAT","enabled":true,"severity":"HIGH"},
                {"ruleCode":"JAVA_HARDCODED_SECRET","enabled":true,"severity":"CRITICAL"},
                {"ruleCode":"JAVA_RESOURCE_LEAK","enabled":true,"severity":"MEDIUM"}]}
                """))
            .andExpect(status().isOk()).andExpect(jsonPath("$.currentVersion").value(2));
        mvc.perform(put(base(org)+"/profiles/"+id).with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"expectedVersion\":1,\"rules\":[]}"))
            .andExpect(status().isBadRequest());
        String stale=body("Ignored").replace("\"name\":\"Ignored\",",
            "\"expectedVersion\":1,");
        mvc.perform(put(base(org)+"/profiles/"+id).with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(stale))
            .andExpect(status().isConflict());
        mvc.perform(get(base(org)+"/profiles/"+id+"/revisions").with(actor("viewer")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].version").value(2))
            .andExpect(jsonPath("$[1].version").value(1));
    }
    @Test void ownerCanCreateReadableVietnamesePolicyName() throws Exception {
        mvc.perform(post(base(org)+"/profiles").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(body("Chính sách Java (v2.0)")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Chính sách Java (v2.0)"));
    }
    @Test void invalidNameReturnsBadRequestWithoutSavingProfile() throws Exception {
        mvc.perform(post(base(org)+"/profiles").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body("!")))
            .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from policy_profile",Integer.class))
            .isZero();
    }
    @Test void changingOtherTenantPolicyIsNotAllowed() throws Exception {
        mvc.perform(post(base(foreign)+"/profiles").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body("Other")))
            .andExpect(status().isForbidden());
    }
}
