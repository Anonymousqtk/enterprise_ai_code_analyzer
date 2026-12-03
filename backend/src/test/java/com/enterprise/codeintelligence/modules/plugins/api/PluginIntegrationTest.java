package com.enterprise.codeintelligence.modules.plugins.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.enterprise.codeintelligence.PlatformApplication;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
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
@Import(PluginIntegrationTest.IsolatedTestSecurity.class)
@Testcontainers
@Transactional
class PluginIntegrationTest {
    private static final String ISSUER="http://127.0.0.1:8180/realms/atlas-dev";
    @Container static PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:17-alpine");
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",postgres::getJdbcUrl);
        registry.add("spring.datasource.username",postgres::getUsername);
        registry.add("spring.datasource.password",postgres::getPassword);
        registry.add("app.plugins.sandbox.enabled",()->"false");
    }
    @TestConfiguration
    static class IsolatedTestSecurity {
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
    UUID org,project,snapshot,foreign;
    @BeforeEach void seed(){
        org=UUID.randomUUID();project=UUID.randomUUID();
        snapshot=UUID.randomUUID();foreign=UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)",org,"Plugin Org");
        jdbc.update("insert into iam_organization(id,name) values (?,?)",foreign,"Other Org");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",
            project,org,"Project");
        for(String sub:new String[]{"owner","viewer","outsider"})
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)",ISSUER,sub);
        grant("owner","ORG_OWNER",null);
        grant("viewer","VIEWER",project);
        byte[] bytes="class A {}".getBytes(StandardCharsets.UTF_8);
        String hash;
        try{
            hash=HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
        jdbc.update("""
            insert into source_snapshot(id,organization_id,project_id,kind,display_name,
              sha256,byte_count,entry_count,content,actor_issuer,actor_subject)
            values(?,?,?,?,?,?,?,?,?,?,?)
            """,snapshot,org,project,"FILE","A.java",hash,bytes.length,1,bytes,ISSUER,"owner");
        jdbc.update("""
            insert into source_index(snapshot_id,organization_id,project_id,sha256,
              file_count,line_count,dependency_count) values(?,?,?,?,?,?,?)
            """,snapshot,org,project,hash,1,1,0);
    }
    private void grant(String subject,String role,UUID scope){
        jdbc.update("""
            insert into iam_membership(principal_id,organization_id,project_id,role_id)
            select u.id,?,?,r.id from iam_principal u cross join iam_role r
            where u.issuer=? and u.subject=? and r.code=?
            """,org,scope,ISSUER,subject,role);
    }
    private org.springframework.test.web.servlet.request.RequestPostProcessor actor(String sub){
        return jwt().jwt(token->token.issuer(ISSUER).subject(sub));
    }
    private String base(UUID organization){
        return "/api/v1/organizations/"+organization+"/projects/"+project+"/plugins";
    }
    private String runUrl(UUID organization,UUID source){
        return base(organization)+"/atlas-metadata-probe/runs/"+source;
    }

    @Test void onlyApprovedManifestIsListedAndSandboxIsOffByDefault() throws Exception {
        mvc.perform(get(base(org)).with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value("atlas-metadata-probe"))
            .andExpect(jsonPath("$[0].capability").value("INDEX_METADATA"))
            .andExpect(jsonPath("$[0].trustState").value("APPROVED"));
        mvc.perform(get(base(org)+"/sandbox").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(false))
            .andExpect(jsonPath("$.imagePinned").value(false));
    }
    @Test void ownerCanRequestProbeButFailClosedAndAuditWhenDisabled() throws Exception {
        mvc.perform(post(runUrl(org,snapshot)).with(actor("owner")).with(csrf()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("BLOCKED"))
            .andExpect(jsonPath("$.reason").value("SANDBOX_DISABLED"))
            .andExpect(jsonPath("$.inputFiles").value(1));
        mvc.perform(get(base(org)+"/runs").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("BLOCKED"));
        Integer saved=jdbc.queryForObject("""
            select count(*) from plugin_sandbox_run where organization_id=? and
              project_id=? and status='BLOCKED'
            """,Integer.class,org,project);
        assertThat(saved).isEqualTo(1);
    }
    @Test void viewerOutsiderAndWrongTenantCannotRun() throws Exception {
        mvc.perform(post(runUrl(org,snapshot)).with(actor("viewer")).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(post(runUrl(org,snapshot)).with(actor("outsider")).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(get(base(foreign)).with(actor("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(post(runUrl(foreign,snapshot)).with(actor("owner")).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(get(base(org)+"/runs")).andExpect(status().isUnauthorized());
        Integer saved=jdbc.queryForObject("select count(*) from plugin_sandbox_run",
            Integer.class);
        assertThat(saved).isZero();
    }
    @Test void rejectsUnknownAndUnindexedPluginsWithoutCreatingRuns() throws Exception {
        mvc.perform(post(base(org)+"/unknown/runs/"+snapshot)
            .with(actor("owner")).with(csrf())).andExpect(status().isNotFound());
        jdbc.update("delete from source_index where snapshot_id=?",snapshot);
        mvc.perform(post(runUrl(org,snapshot)).with(actor("owner")).with(csrf()))
            .andExpect(status().isConflict());
        Integer saved=jdbc.queryForObject("select count(*) from plugin_sandbox_run",
            Integer.class);
        assertThat(saved).isZero();
    }
    @Test void inactiveProjectCannotListOrRun() throws Exception {
        jdbc.update("update iam_project set active=false where id=?",project);
        mvc.perform(get(base(org)).with(actor("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(post(runUrl(org,snapshot)).with(actor("owner")).with(csrf()))
            .andExpect(status().isForbidden());
    }
}
