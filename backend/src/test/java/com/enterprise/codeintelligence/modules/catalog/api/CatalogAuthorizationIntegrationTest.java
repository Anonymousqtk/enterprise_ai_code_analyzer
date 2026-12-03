package com.enterprise.codeintelligence.modules.catalog.api;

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
@Import(CatalogAuthorizationIntegrationTest.ScopedSecurity.class)
@Testcontainers
@Transactional
class CatalogAuthorizationIntegrationTest {
    private static final String ISSUER="http://127.0.0.1:8180/realms/atlas-dev";
    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",postgres::getJdbcUrl);
        registry.add("spring.datasource.username",postgres::getUsername);
        registry.add("spring.datasource.password",postgres::getPassword);
    }

    @TestConfiguration
    static class ScopedSecurity {
        @Bean @Order(0)
        SecurityFilterChain catalogSecurity(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/v1/organizations/**")
                .exceptionHandling(ex->ex.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth->auth.anyRequest().authenticated())
                .build();
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    private UUID org;
    private UUID foreign;

    @BeforeEach
    void setup() {
        org=UUID.randomUUID();foreign=UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)",org,"Org A");
        jdbc.update("insert into iam_organization(id,name) values (?,?)",foreign,"Org B");
        for(String subject : new String[]{"owner","manager","outsider"}) {
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)",ISSUER,subject);
        }
        assign("owner","ORG_OWNER");
        assign("manager","ORG_MANAGER");
    }

    private void assign(String user,String role) {
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,role_id)
            select u.id,?,r.id from iam_principal u cross join iam_role r
            where u.issuer=? and u.subject=? and r.code=?
            """,org,ISSUER,user,role);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor actor(String subject) {
        return jwt().jwt(token->token.issuer(ISSUER).subject(subject));
    }

    private String base(UUID scope) {
        return "/api/v1/organizations/"+scope+"/catalogs";
    }

    private UUID createType() throws Exception {
        String body=mvc.perform(post(base(org)+"/types").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"PROGRAMMING_LANGUAGE\",\"name\":\"Languages\"}"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return UUID.fromString(new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(body).get("id").asText());
    }

    private UUID createItem() throws Exception {
        String body=mvc.perform(post(base(org)+"/PROGRAMMING_LANGUAGE/items")
            .with(actor("owner")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"JAVA","name":"Java","sortOrder":1,"metadata":{"family":"JVM"}}
                """))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return UUID.fromString(new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(body).get("id").asText());
    }

    @Test
    void anonymousAndCrossOrganizationRequestsFailClosed() throws Exception {
        mvc.perform(get(base(org)+"/types")).andExpect(status().isUnauthorized());
        mvc.perform(get(base(org)+"/types").with(actor("outsider")))
           .andExpect(status().isForbidden());
        mvc.perform(get(base(foreign)+"/types").with(actor("owner")))
           .andExpect(status().isForbidden());
        mvc.perform(get(base(org)+"/types")
            .with(jwt().jwt(token->token.issuer(ISSUER).subject("outsider")
                .claim("role","ORG_OWNER"))))
           .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanCreateReadUpdateDeactivateAndAudit() throws Exception {
        createType();
        UUID id=createItem();
        mvc.perform(get(base(org)+"/PROGRAMMING_LANGUAGE/items").with(actor("owner")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].code").value("JAVA"))
            .andExpect(jsonPath("$[0].metadata.family").value("JVM"))
            .andExpect(jsonPath("$[0].version").value(0));
        mvc.perform(put(base(org)+"/PROGRAMMING_LANGUAGE/items/"+id)
            .with(actor("owner")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name":"Java SE","description":"Updated","sortOrder":3,
                  "metadata":{"family":"JVM"},"expectedVersion":0}
                """)).andExpect(status().isNoContent());
        mvc.perform(put(base(org)+"/PROGRAMMING_LANGUAGE/items/"+id)
            .with(actor("owner")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name":"stale","sortOrder":0,"metadata":{},"expectedVersion":0}
                """)).andExpect(status().isConflict());
        mvc.perform(delete(base(org)+"/PROGRAMMING_LANGUAGE/items/"+id+"?expectedVersion=1")
            .with(actor("owner")).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(base(org)+"/PROGRAMMING_LANGUAGE/items").with(actor("owner")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        Integer count=jdbc.queryForObject(
            "select count(*) from sys_catalog_audit where organization_id=?",
            Integer.class,org);
        assertThat(count).isEqualTo(4);
        Integer retained=jdbc.queryForObject(
            "select count(*) from sys_catalog_item where id=? and active=false",
            Integer.class,id);
        assertThat(retained).isEqualTo(1);
    }

    @Test
    void managersCanReadButCannotModifyCatalogs() throws Exception {
        createType();
        mvc.perform(get(base(org)+"/types").with(actor("manager")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].code").value("PROGRAMMING_LANGUAGE"));
        mvc.perform(post(base(org)+"/types").with(actor("manager")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"FRAMEWORK\",\"name\":\"Framework\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void duplicateCodesAndInvalidMetadataAreRejected() throws Exception {
        createType();createItem();
        mvc.perform(post(base(org)+"/PROGRAMMING_LANGUAGE/items")
            .with(actor("owner")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"JAVA\",\"name\":\"Duplicate\",\"sortOrder\":0}"))
            .andExpect(status().isConflict());
        mvc.perform(post(base(org)+"/PROGRAMMING_LANGUAGE/items")
            .with(actor("owner")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"PYTHON\",\"name\":\"Python\",\"sortOrder\":0,\"metadata\":[1]}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void organizationBoundaryIsAppliedOnWrites() throws Exception {
        createType();
        mvc.perform(post(base(foreign)+"/PROGRAMMING_LANGUAGE/items")
            .with(actor("owner")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"JAVA\",\"name\":\"Java\",\"sortOrder\":1}"))
            .andExpect(status().isForbidden());
    }
}
