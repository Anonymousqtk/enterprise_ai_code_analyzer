package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.javaanalysis.domain.ExternalReportParser;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.ExternalReportParser.Issue;
import java.io.InputStream;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Reads already-completed SonarQube analysis; never executes a scanner or sends source. */
@Component
@Profile("rbac")
public class SonarQubeReportClient {
    private final String url,token,key,boundSha;
    private final ObjectMapper json;
    private final HttpClient client=HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(5)).build();
    public SonarQubeReportClient(
        @Value("${p10.sonar.url:}") String url,
        @Value("${p10.sonar.token:}") String token,
        @Value("${p10.sonar.project-key:}") String key,
        @Value("${p10.sonar.snapshot-sha256:}") String boundSha,ObjectMapper json){
        this.url=url;this.token=token;this.key=key;this.boundSha=boundSha;this.json=json;
    }
    public boolean configured(){
        try{
            URI uri=URI.create(url);
            boolean local="localhost".equalsIgnoreCase(uri.getHost())
                ||"127.0.0.1".equals(uri.getHost());
            return ("https".equalsIgnoreCase(uri.getScheme())
                ||(local&&"http".equalsIgnoreCase(uri.getScheme())))
                &&uri.getHost()!=null&&uri.getRawUserInfo()==null
                &&uri.getRawQuery()==null&&uri.getRawFragment()==null
                &&(uri.getPath()==null||uri.getPath().isBlank()||"/".equals(uri.getPath()))
                &&!token.isBlank()&&key.matches("[A-Za-z0-9_.:-]{1,150}")
                &&boundSha.matches("[a-f0-9]{64}");
        }catch(IllegalArgumentException e){return false;}
    }
    public boolean matchesSnapshot(String sha){return boundSha.equals(sha);}
    public List<Issue> fetchIssues() {
        if(!configured())throw new IllegalStateException("SONAR_NOT_CONFIGURED");
        List<Issue> all=new ArrayList<>();
        int total=-1;
        for(int page=1;page<=5;page++){
            try{
                String query="/api/issues/search?componentKeys="
                    +URLEncoder.encode(key,StandardCharsets.UTF_8)
                    +"&ps=100&p="+page;
                URI uri=URI.create(url.replaceAll("/+$","")+query);
                HttpRequest request=HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization","Bearer "+token)
                    .header("Accept","application/json").GET().build();
                HttpResponse<InputStream> response=client.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());
                try(InputStream body=response.body()){
                    if(response.statusCode()!=200)
                        throw new IllegalStateException("SONAR_HTTP_"+response.statusCode());
                    byte[] bytes=body.readNBytes(2_000_001);
                    if(bytes.length>2_000_000)
                        throw new IllegalStateException("SONAR_REPORT_TOO_LARGE");
                    var root=json.readTree(new String(bytes,StandardCharsets.UTF_8));
                    total=root.path("total").asInt(-1);
                    if(total<0||total>500)
                        throw new IllegalStateException("SONAR_PAGINATION_UNSUPPORTED");
                    all.addAll(ExternalReportParser.sonarIssues(root));
                    if(all.size()>=total)break;
                }
            }catch(InterruptedException e){
                Thread.currentThread().interrupt();
                throw new IllegalStateException("SONAR_INTERRUPTED");
            }catch(java.io.IOException e){throw new IllegalStateException("SONAR_UNAVAILABLE");}
        }
        if(all.size()!=total)throw new IllegalStateException("SONAR_PAGINATION_INCOMPLETE");
        return List.copyOf(all);
    }
}
