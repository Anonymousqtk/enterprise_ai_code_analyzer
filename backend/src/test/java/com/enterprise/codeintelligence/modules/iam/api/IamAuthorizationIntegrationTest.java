package com.enterprise.codeintelligence.modules.iam.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.enterprise.codeintelligence.PlatformApplication;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(classes = PlatformApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("rbac")
@Import(IamAuthorizationIntegrationTest.ScopedTestSecurity.class)
@Testcontainers
@Transactional
class IamAuthorizationIntegrationTest {
    private static final String ISSUER = "http://127.0.0.1:8180/realms/atlas-dev";
    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @TestConfiguration
    static class ScopedTestSecurity {
        // Test-only JWT authentication. Real JWT signature/issuer/audience remain P02's responsibility.
        @Bean
        @Order(0)
        SecurityFilterChain scopedTestChain(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/v1/organizations/**")
                    .csrf(csrfConfig -> csrfConfig.csrfTokenRepository(new HttpSessionCsrfTokenRepository()))
                    .exceptionHandling(ex -> ex.authenticationEntryPoint(
                            new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    UUID org;
    UUID otherOrg;
    UUID project;

    @BeforeEach
    void seed() {
        org = UUID.randomUUID();
        otherOrg = UUID.randomUUID();
        project = UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)", org, "Test Organization");
        jdbc.update("insert into iam_organization(id,name) values (?,?)", otherOrg, "Foreign Organization");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",
                project,org,"Project A");
        for (String name : new String[]{"owner","viewer","outsider"}) {
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)", ISSUER, name);
        }
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,role_id)
            select u.id, ?, r.id from iam_principal u cross join iam_role r
            where u.subject='owner' and u.issuer=? and r.code='ORG_OWNER'
            """, org, ISSUER);
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,project_id,role_id)
            select u.id, ?, ?, r.id from iam_principal u cross join iam_role r
            where u.subject='viewer' and u.issuer=? and r.code='VIEWER'
            """, org, project, ISSUER);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor principal(String sub) {
        return jwt().jwt(token -> token.issuer(ISSUER).subject(sub));
    }

    private String prefix(UUID id) {
        return "/api/v1/organizations/" + id;
    }

    @Test
    void ownerCanReadMatrixAndMembers() throws Exception {
        mvc.perform(get(prefix(org) + "/permissions/matrix").with(principal("owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roleCode").isNotEmpty());
        mvc.perform(get(prefix(org) + "/memberships").with(principal("owner")))
                .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedAndUnassignedAreDenied() throws Exception {
        mvc.perform(get(prefix(org)+"/permissions/matrix")).andExpect(status().isUnauthorized());
        mvc.perform(get(prefix(org)+"/permissions/matrix").with(principal("outsider")))
                .andExpect(status().isForbidden());
    }

    @Test
    void crossTenantAndInvalidProjectScopeDenied() throws Exception {
        mvc.perform(get(prefix(otherOrg)+"/permissions/matrix").with(principal("owner")))
                .andExpect(status().isForbidden());
        mvc.perform(get(prefix(otherOrg)+"/projects/"+project+"/access").with(principal("owner")))
                .andExpect(status().isForbidden());
        mvc.perform(get(prefix(org)+"/projects/"+UUID.randomUUID()+"/access")
                .with(principal("owner"))).andExpect(status().isForbidden());
    }

    @Test
    void projectMemberCannotReadOrganizationMatrix() throws Exception {
        mvc.perform(get(prefix(org)+"/projects/"+project+"/access").with(principal("viewer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(true));
        mvc.perform(get(prefix(org)+"/permissions/matrix").with(principal("viewer")))
                .andExpect(status().isForbidden());
    }

    @Test
    void selfDeclaredRoleInJwtCannotGrantPermissions() throws Exception {
        mvc.perform(get(prefix(org)+"/permissions/matrix")
                .with(jwt().jwt(token -> token.issuer(ISSUER).subject("outsider")
                        .claim("role","ORG_OWNER")))).andExpect(status().isForbidden());
    }

    @Test
    void onlyOwnerCanGrantAndAudit() throws Exception {
        String json = "{\"issuer\":\""+ISSUER+"\",\"subject\":\"viewer\",\"roleCode\":\"ORG_MANAGER\"}";
        mvc.perform(post(prefix(org)+"/memberships").with(principal("viewer")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden());
        mvc.perform(post(prefix(org)+"/memberships").with(principal("owner")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.membershipId").isNumber());
        Integer audited = jdbc.queryForObject(
                "select count(*) from iam_audit_log where organization_id=? and action='GRANT_ROLE'",
                Integer.class,org);
        assertThat(audited).isEqualTo(1);
    }

    @Test
    void projectScopedOwnerRoleCanBeRevokedWithoutRemovingOrganizationOwner() throws Exception {
        String json = """
            {"issuer":"%s","subject":"viewer","roleCode":"ORG_OWNER","projectId":"%s"}
            """.formatted(ISSUER, project);
        mvc.perform(post(prefix(org)+"/memberships")
                .with(principal("owner")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
        Long id = jdbc.queryForObject("""
            select m.id from iam_membership m
            join iam_principal u on u.id=m.principal_id
            join iam_role r on r.id=m.role_id
            where m.organization_id=? and m.project_id=?
              and u.subject='viewer' and r.code='ORG_OWNER'
            """, Long.class, org, project);
        mvc.perform(delete(prefix(org)+"/memberships/"+id)
                .with(principal("owner")).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void disabledPrincipalsDoNotCountAsSurvivingOwners() throws Exception {
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,role_id)
            select u.id, ?, r.id from iam_principal u cross join iam_role r
            where u.subject='viewer' and u.issuer=? and r.code='ORG_OWNER'
            """, org, ISSUER);
        jdbc.update("update iam_principal set active=false where subject='viewer' and issuer=?",
                ISSUER);
        Long ownerMembership = jdbc.queryForObject("""
            select m.id from iam_membership m
            join iam_role r on r.id=m.role_id
            join iam_principal u on u.id=m.principal_id
            where m.organization_id=? and r.code='ORG_OWNER' and u.subject='owner'
            """, Long.class,org);
        mvc.perform(delete(prefix(org)+"/memberships/"+ownerMembership)
                .with(principal("owner")).with(csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    void lastOrganizationOwnerCannotBeRevoked() throws Exception {
        Long id = jdbc.queryForObject("""
            select m.id from iam_membership m join iam_role r on r.id=m.role_id
            where m.organization_id=? and r.code='ORG_OWNER'
            """, Long.class, org);
        mvc.perform(delete(prefix(org)+"/memberships/"+id)
                .with(principal("owner")).with(csrf())).andExpect(status().isConflict());
    }
}
