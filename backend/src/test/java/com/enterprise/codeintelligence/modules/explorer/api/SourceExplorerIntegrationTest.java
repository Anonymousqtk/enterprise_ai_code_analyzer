package com.enterprise.codeintelligence.modules.explorer.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.enterprise.codeintelligence.PlatformApplication;
import java.nio.charset.StandardCharsets;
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
@Import(SourceExplorerIntegrationTest.TestSecurity.class)
@Testcontainers
@Transactional
class SourceExplorerIntegrationTest {
    private static final String ISSUER="http://127.0.0.1:8180/realms/atlas-dev";
    @Container static PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:17-alpine");
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",postgres::getJdbcUrl);
        registry.add("spring.datasource.username",postgres::getUsername);
        registry.add("spring.datasource.password",postgres::getPassword);
    }
    @TestConfiguration
    static class TestSecurity {
        @Bean @Order(0)
        SecurityFilterChain explorerChain(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/v1/organizations/**")
                .exceptionHandling(ex->ex.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth->auth.anyRequest().authenticated()).build();
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.enterprise.codeintelligence.modules.ingestion.infrastructure.LocalQuarantineStore quarantine;
    UUID org,foreign,project,snapshot;

    @BeforeEach void seed() {
        org=UUID.randomUUID();foreign=UUID.randomUUID();
        project=UUID.randomUUID();snapshot=UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)",org,"Owner Org");
        jdbc.update("insert into iam_organization(id,name) values (?,?)",foreign,"Foreign Org");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",project,org,"Project A");
        for(String sub:new String[]{"owner","viewer","outsider"})
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)",ISSUER,sub);
        grant("owner","ORG_OWNER");
        grant("viewer","VIEWER");
        byte[] content="import java.util.List;\nclass A {}\n".getBytes(StandardCharsets.UTF_8);
        String hash;
        try {
            hash=java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(content));
        } catch(java.security.NoSuchAlgorithmException e) {throw new IllegalStateException(e);}
        jdbc.update("""
            insert into source_snapshot(id,organization_id,project_id,kind,display_name,
                sha256,byte_count,entry_count,content,actor_issuer,actor_subject)
            values(?,?,?,?,?,?,?,?,?,?,?)
            """,snapshot,org,project,"FILE","A.java",hash,content.length,1,content,ISSUER,"owner");
    }
    private void grant(String subject,String role) {
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,project_id,role_id)
            select u.id,?,?,r.id from iam_principal u cross join iam_role r
            where u.issuer=? and u.subject=? and r.code=?
            """,org,"VIEWER".equals(role)?project:null,ISSUER,subject,role);
    }
    private org.springframework.test.web.servlet.request.RequestPostProcessor actor(String sub) {
        return jwt().jwt(t->t.issuer(ISSUER).subject(sub));
    }
    private String path(UUID organization) {
        return "/api/v1/organizations/"+organization+"/projects/"+project
            +"/sources/"+snapshot+"/explorer";
    }

    @Test void ownerIndexesLegacyBytesAndViewerCanReadButNotReindex() throws Exception {
        mvc.perform(get(path(org)).with(actor("owner"))).andExpect(status().isNotFound());
        mvc.perform(post(path(org)).with(actor("viewer")).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(post(path(org)).with(actor("owner")).with(csrf()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fileCount").value(1))
            .andExpect(jsonPath("$.languages[0].language").value("Java"))
            .andExpect(jsonPath("$.dependencies[0].reference").value("java.util.List"));
        mvc.perform(get(path(org)).with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.files[0].path").value("A.java"));
        mvc.perform(post(path(org)).with(actor("owner")).with(csrf()))
            .andExpect(status().isCreated());
        Integer count=jdbc.queryForObject(
            "select count(*) from source_index where snapshot_id=?",Integer.class,snapshot);
        assertThat(count).isEqualTo(1);
    }
    @Test void anonymousAndCrossTenantAccessDenied() throws Exception {
        mvc.perform(get(path(org))).andExpect(status().isUnauthorized());
        mvc.perform(get(path(foreign)).with(actor("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(post(path(foreign)).with(actor("owner")).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(post(path(org)).with(actor("outsider")).with(csrf()))
            .andExpect(status().isForbidden());
    }
    @Test void indexesCurrentDiskBackedP06SnapshotAndRetainsBytes() throws Exception {
        byte[] bytes=("import java.util.List;" + (char)10 + "class A {}" + (char)10)
            .getBytes(StandardCharsets.UTF_8);
        var staged=quarantine.stage(new java.io.ByteArrayInputStream(bytes));
        UUID objectId=UUID.randomUUID();
        String key=quarantine.promote(staged,objectId);
        try {
            jdbc.update("update source_snapshot set content=null,storage_key=? where id=?",
                key,snapshot);
            mvc.perform(post(path(org)).with(actor("owner")).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.languages[0].language").value("Java"))
                .andExpect(jsonPath("$.dependencies[0].reference").value("java.util.List"));
            Integer intact=jdbc.queryForObject(
                "select count(*) from source_snapshot where id=? and content is null and storage_key=?",
                Integer.class,snapshot,key);
            assertThat(intact).isEqualTo(1);
        } finally {
            quarantine.remove(key);
        }
    }

    @Test void tamperedHistoricalBlobIsNotIndexed() throws Exception {
        jdbc.update("update source_snapshot set content=? where id=?",
            "evil".getBytes(StandardCharsets.UTF_8),snapshot);
        mvc.perform(post(path(org)).with(actor("owner")).with(csrf()))
            .andExpect(status().isConflict());
        Integer count=jdbc.queryForObject(
            "select count(*) from source_index where snapshot_id=?",Integer.class,snapshot);
        assertThat(count).isZero();
    }
    @Test void inactiveProjectDenied() throws Exception {
        jdbc.update("update iam_project set active=false where id=?",project);
        mvc.perform(post(path(org)).with(actor("owner")).with(csrf()))
            .andExpect(status().isForbidden());
    }
}
