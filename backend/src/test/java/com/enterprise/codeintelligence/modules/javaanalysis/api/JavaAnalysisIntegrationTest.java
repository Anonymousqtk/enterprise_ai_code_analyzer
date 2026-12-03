package com.enterprise.codeintelligence.modules.javaanalysis.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.enterprise.codeintelligence.PlatformApplication;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
@Import(JavaAnalysisIntegrationTest.TestSecurity.class)
@Testcontainers
@Transactional
class JavaAnalysisIntegrationTest {
    private static final String ISSUER="http://127.0.0.1:8180/realms/atlas-dev";
    @Container static PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:17-alpine");
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",postgres::getJdbcUrl);
        r.add("spring.datasource.username",postgres::getUsername);
        r.add("spring.datasource.password",postgres::getPassword);
    }
    @TestConfiguration
    static class TestSecurity {
        @Bean @Order(0)
        SecurityFilterChain analysisChain(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/v1/organizations/**")
                .exceptionHandling(ex->ex.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(a->a.anyRequest().authenticated()).build();
        }
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    UUID org,project,snapshot,policy,other;
    @BeforeEach void setup() throws Exception{
        org=UUID.randomUUID();other=UUID.randomUUID();project=UUID.randomUUID();
        snapshot=UUID.randomUUID();policy=UUID.randomUUID();
        jdbc.update("insert into iam_organization(id,name) values (?,?)",org,"Analysis org");
        jdbc.update("insert into iam_organization(id,name) values (?,?)",other,"Other org");
        jdbc.update("insert into iam_project(id,organization_id,name) values (?,?,?)",project,org,"Project");
        for(String person:new String[]{"owner","viewer","outsider"})
            jdbc.update("insert into iam_principal(issuer,subject) values (?,?)",ISSUER,person);
        grant("owner","ORG_OWNER",null);grant("viewer","VIEWER",project);
        byte[] bytes=("import java.util.List;\nclass A {\n"+
            " String password = \"secret-value-123\";\n"+
            " String sql = \"select * from t where id=\" + user;\n}\n")
            .getBytes(StandardCharsets.UTF_8);
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        jdbc.update("""
            insert into source_snapshot(id,organization_id,project_id,kind,display_name,
                sha256,byte_count,entry_count,content,actor_issuer,actor_subject)
            values(?,?,?,?,?,?,?,?,?,?,?)
            """,snapshot,org,project,"FILE","A.java",digest,bytes.length,1,bytes,ISSUER,"owner");
        jdbc.update("""
            insert into source_index(snapshot_id,organization_id,project_id,sha256,
                file_count,line_count,dependency_count) values(?,?,?,?,?,?,?)
            """,snapshot,org,project,digest,1,5,1);
        jdbc.update("""
            insert into source_file_index(snapshot_id,organization_id,project_id,path,
                language,byte_count,line_count,symbol_count,truncated)
            values(?,?,?,?,?,?,?,?,?)
            """,snapshot,org,project,"A.java","Java",bytes.length,5,1,false);
        jdbc.update("""
            insert into policy_profile(id,organization_id,project_id,name)
            values(?,?,?,?)
            """,policy,org,project,"Default Test");
        UUID revision=UUID.randomUUID();
        jdbc.update("""
            insert into policy_revision(id,profile_id,version,actor_issuer,actor_subject)
            values(?,?,?,?,?)
            """,revision,policy,1,ISSUER,"owner");
        jdbc.update("""
            insert into policy_revision_rule(revision_id,rule_code,rule_version,enabled,severity)
            select ?,code,rule_version,true,default_severity from policy_rule
            """,revision);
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
        return "/api/v1/organizations/"+o+"/projects/"+project+"/java-analysis";
    }
    private String body(){
        return "{\"snapshotId\":\""+snapshot+"\",\"policyProfileId\":\""+policy+
            "\",\"policyVersion\":1}";
    }
    @Test void ownerAnalyzesAndViewerReadsRedactedFindings() throws Exception{
        String response=mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("COMPLETE"))
            .andExpect(jsonPath("$.scannedFiles").value(1))
            .andExpect(jsonPath("$.findingCount").value(3))
            .andReturn().getResponse().getContentAsString();
        UUID run=UUID.fromString(new tools.jackson.databind.ObjectMapper()
            .readTree(response).get("id").asText());
        mvc.perform(get(base(org)+"/runs/"+run+"/findings").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(content().string(not(containsString("secret-value-123"))));
        mvc.perform(get(base(org)+"/runs/"+run+"/coverage").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verification").value("VERIFIED_LIMITED"))
            .andExpect(jsonPath("$.expectedJavaFiles").value(1))
            .andExpect(jsonPath("$.scannedFiles").value(1))
            .andExpect(jsonPath("$.skippedFiles").value(0))
            .andExpect(jsonPath("$.enabledRules").value(5))
            .andExpect(jsonPath("$.executedRules").value(5))
            .andExpect(jsonPath("$.unsupportedRules").value(0))
            .andExpect(jsonPath("$.files[0].status").value("SCANNED"));
        assertThat(jdbc.queryForObject("select count(*) from java_analysis_file_coverage",
            Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from java_analysis_rule_coverage",
            Integer.class)).isEqualTo(5);
        assertThat(jdbc.queryForObject("select count(*) from java_analysis_finding",
            Integer.class)).isEqualTo(3);
    }
    @Test void verifiedLimitedRequiresEveryEnabledRuleSupportedAndAllJavaFilesScanned()
        throws Exception{
        jdbc.update("""
            update policy_revision_rule set enabled=false
            where rule_code in ('JAVA_COMPLEX_METHOD','JAVA_RESOURCE_LEAK')
            and revision_id in (select id from policy_revision where profile_id=?)
            """,policy);
        String result=mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("COMPLETE"))
            .andReturn().getResponse().getContentAsString();
        UUID run=UUID.fromString(new tools.jackson.databind.ObjectMapper()
            .readTree(result).get("id").asText());
        mvc.perform(get(base(org)+"/runs/"+run+"/coverage").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verification").value("VERIFIED_LIMITED"))
            .andExpect(jsonPath("$.expectedJavaFiles").value(1))
            .andExpect(jsonPath("$.scannedFiles").value(1))
            .andExpect(jsonPath("$.enabledRules").value(3))
            .andExpect(jsonPath("$.executedRules").value(3))
            .andExpect(jsonPath("$.unsupportedRules").value(0));
    }
    @Test void historicalRunWithoutManifestIsNotClaimedVerified() throws Exception{
        UUID run=UUID.randomUUID();
        String sha=jdbc.queryForObject("select sha256 from source_index where snapshot_id=?",
            String.class,snapshot);
        UUID revision=jdbc.queryForObject(
            "select id from policy_revision where profile_id=?",UUID.class,policy);
        jdbc.update("""
            insert into java_analysis_run(id,organization_id,project_id,snapshot_id,
                source_sha256,policy_profile_id,policy_revision_id,policy_version,analyzer_version,
                status,java_files,scanned_files,skipped_files,finding_count,
                actor_issuer,actor_subject)
            values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,run,org,project,snapshot,sha,policy,revision,1,"p10-lexical-1.0",
            "COMPLETE",1,1,0,0,ISSUER,"owner");
        mvc.perform(get(base(org)+"/runs/"+run+"/coverage").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verification").value("UNVERIFIED"));
    }
    @Test void noIndexedJavaNeverCountsAsAnalyzed() throws Exception{
        jdbc.update("update source_file_index set language='Other' where snapshot_id=?",
            snapshot);
        String result=mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PARTIAL"))
            .andExpect(jsonPath("$.javaFiles").value(0))
            .andReturn().getResponse().getContentAsString();
        UUID run=UUID.fromString(new tools.jackson.databind.ObjectMapper()
            .readTree(result).get("id").asText());
        mvc.perform(get(base(org)+"/runs/"+run+"/coverage").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verification").value("INCOMPLETE"))
            .andExpect(jsonPath("$.totalSnapshotFiles").value(1))
            .andExpect(jsonPath("$.nonJavaFiles").value(1))
            .andExpect(jsonPath("$.expectedJavaFiles").value(0))
            .andExpect(jsonPath("$.executedRules").value(0))
            .andExpect(jsonPath("$.rules[?(@.ruleCode == 'JAVA_UNUSED_IMPORT')].status").value(
                hasItem("NOT_RUN_NO_FILES")));
    }
    @Test void malformedEncodingIsRecordedAsSkipped() throws Exception{
        byte[] malformed=new byte[]{(byte)0xc3,(byte)0x28};
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(malformed));
        jdbc.update("update source_snapshot set content=?,sha256=?,byte_count=? where id=?",
            malformed,digest,malformed.length,snapshot);
        jdbc.update("update source_index set sha256=? where snapshot_id=?",digest,snapshot);
        String result=mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PARTIAL"))
            .andExpect(jsonPath("$.skippedFiles").value(1))
            .andReturn().getResponse().getContentAsString();
        UUID run=UUID.fromString(new tools.jackson.databind.ObjectMapper()
            .readTree(result).get("id").asText());
        mvc.perform(get(base(org)+"/runs/"+run+"/coverage").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verification").value("INCOMPLETE"))
            .andExpect(jsonPath("$.files[0].status").value("SKIPPED_ENCODING"));
    }
    @Test void invalidJavaIsSkippedAndNeverReportedAsFullyAnalyzed() throws Exception{
        byte[] broken="class Broken { void foo( { }".getBytes(StandardCharsets.UTF_8);
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(broken));
        jdbc.update("update source_snapshot set content=?,sha256=?,byte_count=? where id=?",
            broken,digest,broken.length,snapshot);
        jdbc.update("update source_index set sha256=? where snapshot_id=?",digest,snapshot);
        String response=mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PARTIAL"))
            .andExpect(jsonPath("$.scannedFiles").value(0))
            .andExpect(jsonPath("$.skippedFiles").value(1))
            .andReturn().getResponse().getContentAsString();
        UUID run=UUID.fromString(new tools.jackson.databind.ObjectMapper()
            .readTree(response).get("id").asText());
        mvc.perform(get(base(org)+"/runs/"+run+"/coverage").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verification").value("INCOMPLETE"))
            .andExpect(jsonPath("$.files[0].status").value("SKIPPED_PARSE_ERROR"));
    }
    @Test void projectReaderCanSeeActualEngineCapabilitiesButNotForeignScope()
        throws Exception{
        mvc.perform(get(base(org)+"/capabilities").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scanReadiness").value("AST_ONLY"))
            .andExpect(jsonPath("$.engines[?(@.id == 'java-ast')].status")
                .value(hasItem("IMPLEMENTED_LIMITED")))
            .andExpect(jsonPath("$.engines[?(@.id == 'codeql')].status")
                .value(hasItem("NOT_INTEGRATED")));
        mvc.perform(get(base(other)+"/capabilities").with(actor("owner")))
            .andExpect(status().isForbidden());
    }
    @Test void pmdWorkerIsDisabledByDefaultAndTenantScoped() throws Exception{
        mvc.perform(get(base(org)+"/pmd/config").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(false))
            .andExpect(jsonPath("$.ready").value(false))
            .andExpect(jsonPath("$.reasonCode").value("DISABLED"))
            .andExpect(jsonPath("$.mode").value("PMD_SOURCE_ONLY"));
        mvc.perform(post(base(org)+"/pmd/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"snapshotId\":\""+snapshot+"\"}"))
            .andExpect(status().isServiceUnavailable());
        mvc.perform(get(base(org)+"/pmd/runs").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(base(other)+"/pmd/config").with(actor("owner")))
            .andExpect(status().isForbidden());
        mvc.perform(get(base(other)+"/pmd/runs").with(actor("owner")))
            .andExpect(status().isForbidden());
    }
    @Test void pmdPersistedFindingsAreScopedAndSourceTextIsNotPersisted() throws Exception{
        UUID run=UUID.randomUUID();
        String sha=jdbc.queryForObject("select sha256 from source_index where snapshot_id=?",
            String.class,snapshot);
        jdbc.update("""
            insert into java_pmd_run(id,organization_id,project_id,snapshot_id,
                snapshot_sha256,engine_version,engine_image,status,java_files,
                examined_files,finding_count,actor_issuer,actor_subject)
            values(?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,run,org,project,snapshot,sha,"7.29.0","pmdcode/pmd@sha256:"+"a".repeat(64),
            "SUCCEEDED",1,1,1,ISSUER,"owner");
        jdbc.update("""
            insert into java_pmd_finding(id,run_id,native_rule,path,line_number,
                priority,description)
            values(?,?,?,?,?,?,?)
            """,UUID.randomUUID(),run,"AvoidCatchingThrowable","A.java",2,2,
            "PMD reported AvoidCatchingThrowable; inspect source at indicated line.");
        mvc.perform(get(base(org)+"/pmd/runs/"+run+"/findings").with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].ruleCode").value("AvoidCatchingThrowable"))
            .andExpect(content().string(not(containsString("secret-value-123"))));
        mvc.perform(get(base(other)+"/pmd/runs/"+run+"/findings").with(actor("owner")))
            .andExpect(status().isForbidden());
    }
    @Test void sourceEnginesAreOffByDefaultAndForeignTenantsCannotRead() throws Exception {
        for(String engine:new String[]{"checkstyle","semgrep"}){
            String endpoint=base(org)+"/source-engines/"+engine;
            mvc.perform(get(endpoint+"/config").with(actor("viewer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ready").value(false))
                .andExpect(jsonPath("$.reasonCode").value("DISABLED"));
            mvc.perform(get(endpoint+"/runs").with(actor("viewer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
            mvc.perform(post(endpoint+"/runs").with(actor("owner")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"snapshotId\":\""+snapshot+"\"}"))
                .andExpect(status().isServiceUnavailable());
            mvc.perform(get(base(other)+"/source-engines/"+engine+"/config")
                .with(actor("owner"))).andExpect(status().isForbidden());
        }
    }
    @Test void authorizedRemediationContextIsScopedAndRedactsSecrets() throws Exception {
        String response=mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        UUID run=UUID.fromString(new tools.jackson.databind.ObjectMapper()
            .readTree(response).get("id").asText());
        UUID secretFinding=jdbc.queryForObject("""
            select id from java_analysis_finding
            where run_id=? and rule_code='JAVA_HARDCODED_SECRET'
            """,UUID.class,run);
        UUID sqlFinding=jdbc.queryForObject("""
            select id from java_analysis_finding
            where run_id=? and rule_code='JAVA_SQL_CONCAT'
            """,UUID.class,run);
        String query="?engine=AST&runId="+run+"&findingId="+secretFinding;
        mvc.perform(get(base(org)+"/remediation/source-context"+query)
            .with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.path").value("A.java"))
            .andExpect(jsonPath("$.lineNumber").value(3))
            .andExpect(jsonPath("$.redacted").value(true))
            .andExpect(jsonPath("$.code").value(containsString("REDACTED")))
            .andExpect(content().string(not(containsString("secret-value-123"))));
        mvc.perform(get(base(org)+"/remediation/source-context?engine=AST&runId="
            +run+"&findingId="+sqlFinding).with(actor("viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lineNumber").value(4))
            .andExpect(jsonPath("$.code").value(containsString("select * from t")));
        mvc.perform(get(base(org)+"/remediation/source-context"+query)
            .with(actor("outsider"))).andExpect(status().isForbidden());
        mvc.perform(get(base(other)+"/remediation/source-context"+query)
            .with(actor("owner"))).andExpect(status().isForbidden());
        mvc.perform(get(base(org)+"/remediation/source-context?engine=AST&runId="
            +run+"&findingId="+UUID.randomUUID()).with(actor("viewer")))
            .andExpect(status().isNotFound());
    }
    @Test void viewerAndForeignTenantCannotRun() throws Exception{
        mvc.perform(post(base(org)+"/runs").with(actor("viewer")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isForbidden());
        mvc.perform(post(base(other)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isForbidden());
        mvc.perform(get(base(org)+"/runs")).andExpect(status().isUnauthorized());
        mvc.perform(get(base(other)+"/runs/"+UUID.randomUUID()+"/coverage")
            .with(actor("owner"))).andExpect(status().isForbidden());
        mvc.perform(post(base(org)+"/runs").with(actor("outsider")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isForbidden());
    }
    @Test void rejectsUnknownRevisionAndTamperedSnapshot() throws Exception{
        mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(body().replace("\"policyVersion\":1","\"policyVersion\":99")))
            .andExpect(status().isNotFound());
        jdbc.update("update source_snapshot set content=? where id=?",
            "tampered".getBytes(StandardCharsets.UTF_8),snapshot);
        mvc.perform(post(base(org)+"/runs").with(actor("owner")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(body()))
            .andExpect(status().isConflict());
    }
}
