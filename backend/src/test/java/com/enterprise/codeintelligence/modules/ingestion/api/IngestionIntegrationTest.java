package com.enterprise.codeintelligence.modules.ingestion.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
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
import org.springframework.mock.web.MockMultipartFile;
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
@Import(IngestionIntegrationTest.ScopedSecurity.class)
@Testcontainers
@Transactional
class IngestionIntegrationTest {
    private static final String ISSUER="http://127.0.0.1:8180/realms/atlas-dev";
    @Container static PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:17-alpine");
    @DynamicPropertySource
    static void db(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",postgres::getJdbcUrl);
        registry.add("spring.datasource.username",postgres::getUsername);
        registry.add("spring.datasource.password",postgres::getPassword);
    }
    @TestConfiguration
    static class ScopedSecurity {
        @Bean @Order(0)
        SecurityFilterChain testChain(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/v1/organizations/**")
                .exceptionHandling(ex->ex.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(a->a.anyRequest().authenticated()).build();
        }
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    UUID org,foreign,project,foreignProject;
    @BeforeEach
    void seed() {
        org=UUID.randomUUID();foreign=UUID.randomUUID();
        project=UUID.randomUUID();foreignProject=UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)",org,"A");
        jdbc.update("insert into iam_organization(id,name) values (?,?)",foreign,"B");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",project,org,"A1");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",
            foreignProject,foreign,"B1");
        for(String sub:new String[]{"owner","developer","viewer","outsider"})
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)",ISSUER,sub);
        grant("owner","ORG_OWNER",org,null);
        grant("developer","DEVELOPER",org,project);
        grant("viewer","VIEWER",org,project);
    }
    private void grant(String sub,String role,UUID organization,UUID scope) {
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,project_id,role_id)
            select u.id,?,?,r.id from iam_principal u cross join iam_role r
            where u.issuer=? and u.subject=? and r.code=?
            """,organization,scope,ISSUER,sub,role);
    }
    private org.springframework.test.web.servlet.request.RequestPostProcessor user(String sub) {
        return jwt().jwt(t->t.issuer(ISSUER).subject(sub));
    }
    private String path(UUID o,UUID p) {
        return "/api/v1/organizations/"+o+"/projects/"+p+"/sources";
    }
    @Test void ownerAndDeveloperCanImportWithAuditAndHash() throws Exception {
        mvc.perform(post(path(org,project)+"/snippet").with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Example.java\",\"code\":\"class Example {}\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.kind").value("SNIPPET"))
            .andExpect(jsonPath("$.state").value("QUARANTINED"))
            .andExpect(jsonPath("$.sha256").isNotEmpty());
        mvc.perform(post(path(org,project)+"/snippet").with(user("developer")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Hello.java\",\"code\":\"class Hello {}\"}"))
            .andExpect(status().isCreated());
        mvc.perform(get(path(org,project)).with(user("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));
        Integer count=jdbc.queryForObject(
            "select count(*) from source_ingestion_audit where organization_id=? and project_id=?",
            Integer.class,org,project);
        assertThat(count).isEqualTo(2);
        String storageKey=jdbc.queryForObject(
            "select storage_key from source_snapshot where display_name='Example.java'",
            String.class);
        assertThat(storageKey).endsWith(".snapshot");
        Boolean noBlob=jdbc.queryForObject(
            "select content is null from source_snapshot where display_name='Example.java'",
            Boolean.class);
        assertThat(noBlob).isTrue();
    }
    @Test void cannotImportAsViewerOutsiderOrCrossTenant() throws Exception {
        String body="{\"name\":\"A.java\",\"code\":\"class A {}\"}";
        for(String sub:new String[]{"viewer","outsider"}) {
            mvc.perform(post(path(org,project)+"/snippet").with(user(sub)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        }
        mvc.perform(post(path(foreign,foreignProject)+"/snippet")
            .with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        mvc.perform(get(path(foreign,foreignProject)).with(user("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(get(path(org,project))).andExpect(status().isUnauthorized());
        mvc.perform(post(path(org,project)+"/snippet")
            .with(jwt().jwt(t->t.issuer(ISSUER).subject("outsider").claim("role","ORG_OWNER")))
            .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
    }
    @Test void unsafeZipReturnsSpecificSafeValidationDetail() throws Exception {
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
        try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(out)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("../private.txt"));
            zip.write("no".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        var unsafe=new MockMultipartFile("file","source.zip","application/zip",
            out.toByteArray());
        mvc.perform(multipart(path(org,project)+"/upload").file(unsafe)
            .with(user("owner")).with(csrf()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("Unsafe archive path component"));
        Integer saved=jdbc.queryForObject(
            "select count(*) from source_snapshot where organization_id=?",
            Integer.class,org);
        assertThat(saved).isZero();
    }

    @Test void multipartFileAndInvalidSourceBehaveSafely() throws Exception {
        var file=new MockMultipartFile("file","Example.java","text/plain",
            "class Example {}".getBytes());
        mvc.perform(multipart(path(org,project)+"/upload").file(file)
            .with(user("owner")).with(csrf()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.kind").value("FILE"));
        var invalid=new MockMultipartFile("file","../secrets.txt","text/plain",
            "secret".getBytes());
        mvc.perform(multipart(path(org,project)+"/upload").file(invalid)
            .with(user("owner")).with(csrf())).andExpect(status().isBadRequest());
    }
    @Test void zipLargerThanTwoMiBUsesFileBackedQuarantine() throws Exception {
        byte[] random=new byte[3*1024*1024];
        new java.util.Random(42).nextBytes(random);
        java.io.ByteArrayOutputStream output=new java.io.ByteArrayOutputStream();
        try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(output)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("src/binary.dat"));
            zip.write(random);
            zip.closeEntry();
        }
        var archive=new MockMultipartFile("file","project.zip","application/zip",
            output.toByteArray());
        mvc.perform(multipart(path(org,project)+"/upload").file(archive)
            .with(user("owner")).with(csrf()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.kind").value("ZIP"))
            .andExpect(jsonPath("$.byteCount").value(
                greaterThan(2097152)));
        Integer stored=jdbc.queryForObject(
            "select count(*) from source_snapshot where kind='ZIP' and content is null and storage_key is not null",
            Integer.class);
        assertThat(stored).isEqualTo(1);
    }
    @Test void githubRejectsUnpinnedAndArbitraryHostWithoutNetworking() throws Exception {
        mvc.perform(post(path(org,project)+"/github").with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"owner\":\"example.com\",\"repository\":\"repo\",\"commitSha\":\"main\"}"))
            .andExpect(status().isBadRequest());
    }
    @Test void inactiveProjectDeniedAndNoDataLeak() throws Exception {
        jdbc.update("update iam_project set active=false where id=?",project);
        mvc.perform(get(path(org,project)).with(user("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(post(path(org,project)+"/snippet").with(user("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"A.java\",\"code\":\"class A {}\"}"))
            .andExpect(status().isForbidden());
    }
}
