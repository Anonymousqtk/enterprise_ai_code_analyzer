package com.enterprise.codeintelligence.modules.workspace.api;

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
@Import(WorkspaceIntegrationTest.ScopedSecurity.class)
@Testcontainers
@Transactional
class WorkspaceIntegrationTest {
    private static final String ISSUER="http://127.0.0.1:8180/realms/atlas-dev";
    @Container static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",postgres::getJdbcUrl);
        r.add("spring.datasource.username",postgres::getUsername);
        r.add("spring.datasource.password",postgres::getPassword);
    }
    @TestConfiguration
    static class ScopedSecurity {
        @Bean @Order(0)
        SecurityFilterChain workspaceChain(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/v1/organizations/**","/api/v1/organizations")
                .exceptionHandling(ex->ex.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(a->a.anyRequest().authenticated())
                .build();
        }
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    UUID org,foreign,project;
    @BeforeEach
    void setup() {
        org=UUID.randomUUID();foreign=UUID.randomUUID();project=UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)",org,"Main Org");
        jdbc.update("insert into iam_organization(id,name) values (?,?)",foreign,"Foreign Org");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",project,org,"P03 Existing Project");
        for(String subject:new String[]{"owner","manager","viewer","outsider"}) {
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)",ISSUER,subject);
        }
        grant("owner","ORG_OWNER",org,null);
        grant("manager","ORG_MANAGER",org,null);
        grant("viewer","VIEWER",org,project);
    }
    private void grant(String subject,String role,UUID organization,UUID scope) {
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,project_id,role_id)
            select u.id,?,?,r.id from iam_principal u cross join iam_role r
            where u.issuer=? and u.subject=? and r.code=?
            """,organization,scope,ISSUER,subject,role);
    }
    private org.springframework.test.web.servlet.request.RequestPostProcessor user(String sub) {
        return jwt().jwt(t->t.issuer(ISSUER).subject(sub));
    }
    private String base(UUID id) { return "/api/v1/organizations/"+id; }
    private UUID create() throws Exception {
        var response=mvc.perform(post(base(org)+"/projects").with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"New Project\",\"description\":\"P05 test\"}"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return UUID.fromString(new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(response).get("id").asText());
    }

    @Test
    void ownerCanListOwnOrganizationNotForeignOne() throws Exception {
        mvc.perform(get("/api/v1/organizations").with(user("owner")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(org.toString()))
            .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(base(foreign)).with(user("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/organizations").with(user("outsider")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
    @Test
    void anonymousAndSpoofedRoleDenied() throws Exception {
        mvc.perform(get("/api/v1/organizations")).andExpect(status().isUnauthorized());
        mvc.perform(post(base(org)+"/projects").with(user("outsider")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Hack\"}")).andExpect(status().isForbidden());
        mvc.perform(post(base(org)+"/projects").with(jwt().jwt(t->t.issuer(ISSUER)
            .subject("outsider").claim("role","ORG_OWNER"))).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Hack\"}")).andExpect(status().isForbidden());
    }
    @Test
    void managerCanCreateAndEditButNotRenameOrganization() throws Exception {
        mvc.perform(post(base(org)+"/projects").with(user("manager")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Managed\",\"description\":\"\"}"))
            .andExpect(status().isCreated());
        mvc.perform(put(base(org)).with(user("manager")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Hijacked\",\"expectedVersion\":0}"))
            .andExpect(status().isForbidden());
    }
    @Test
    void ownerCrudUsesVersionAuditAndSoftDeactivation() throws Exception {
        UUID id=create();
        mvc.perform(get(base(org)+"/projects").with(user("owner")))
            .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.id=='"+id+"')].name").exists());
        mvc.perform(put(base(org)+"/projects/"+id).with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Renamed\",\"description\":\"new\",\"expectedVersion\":0}"))
            .andExpect(status().isNoContent());
        mvc.perform(put(base(org)+"/projects/"+id).with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Stale\",\"expectedVersion\":0}"))
            .andExpect(status().isConflict());
        mvc.perform(delete(base(org)+"/projects/"+id+"?expectedVersion=1")
            .with(user("owner")).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(base(org)+"/projects/"+id).with(user("owner")))
            .andExpect(status().isForbidden());
        Integer audit=jdbc.queryForObject(
            "select count(*) from workspace_audit where organization_id=? and entity_id=?",
            Integer.class,org,id);
        assertThat(audit).isEqualTo(3);
        Integer retained=jdbc.queryForObject(
            "select count(*) from iam_project where id=? and active=false",
            Integer.class,id);
        assertThat(retained).isEqualTo(1);
    }
    @Test
    void projectScopedViewerCanReadOnlyAssignedProject() throws Exception {
        mvc.perform(get(base(org)+"/projects/"+project).with(user("viewer")))
            .andExpect(status().isOk());
        mvc.perform(get(base(org)+"/projects").with(user("viewer")))
            .andExpect(status().isForbidden());
        mvc.perform(post(base(org)+"/projects").with(user("viewer")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Unauthorized\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(get(base(foreign)+"/projects/"+project).with(user("viewer")))
            .andExpect(status().isForbidden());
    }
    @Test
    void ownerRenamesOrganizationWithoutRewritingMemberships() throws Exception {
        mvc.perform(put(base(org)).with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Renamed Organization\",\"expectedVersion\":0}"))
            .andExpect(status().isNoContent());
        mvc.perform(put(base(org)).with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Stale\",\"expectedVersion\":0}"))
            .andExpect(status().isConflict());
        mvc.perform(get(base(org)).with(user("owner")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Renamed Organization"))
            .andExpect(jsonPath("$.version").value(1));
        Integer memberships=jdbc.queryForObject(
            "select count(*) from iam_membership where organization_id=? and active=true",
            Integer.class,org);
        assertThat(memberships).isEqualTo(3);
    }
}
