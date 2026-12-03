package com.enterprise.codeintelligence.modules.ingestion.infrastructure;

import com.enterprise.codeintelligence.modules.ingestion.api.IngestionDtos.GithubRequest;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Public GitHub only; immutable SHA and codeload host allowlist; no free-form URL. */
@Component
public class GithubArchiveFetcher {
    private final HttpClient http=HttpClient.newBuilder().followRedirects(
        HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(7)).build();

    public InputStream fetch(GithubRequest ref) {
        validate(ref);
        String owner=ref.owner(),repo=ref.repository(),sha=ref.commitSha();
        URI api=URI.create("https://api.github.com/repos/"+owner+"/"+repo+"/zipball/"+sha);
        try {
            HttpResponse<Void> initial=http.send(HttpRequest.newBuilder(api)
                .timeout(Duration.ofSeconds(15)).header("Accept","application/vnd.github+json")
                .header("User-Agent","ATLAS-Source-Ingestion-P06")
                .HEAD().build(),HttpResponse.BodyHandlers.discarding());
            if(initial.statusCode()==405) return follow(get(api),owner,repo);
            return follow(initial,owner,repo);
        } catch(IOException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub request failed");
        } catch(InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub request interrupted");
        }
    }

    private HttpResponse<InputStream> get(URI uri)
        throws IOException,InterruptedException {
        return http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(35))
            .header("User-Agent","ATLAS-Source-Ingestion-P06")
            .header("Accept","application/vnd.github+json").GET().build(),
            HttpResponse.BodyHandlers.ofInputStream());
    }

    private InputStream follow(HttpResponse<?> response,String owner,String repo)
        throws IOException,InterruptedException {
        if(response.statusCode()!=302 && response.statusCode()!=301) {
            if(response.body() instanceof InputStream body) body.close();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "GitHub did not provide a public archive redirect");
        }
        String location=response.headers().firstValue("location")
            .orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Missing redirect"));
        URI locationUri=URI.create(location);
        if(!"https".equals(locationUri.getScheme()) ||
           !"codeload.github.com".equals(locationUri.getHost()) ||
           locationUri.getPort()!=-1 || locationUri.getUserInfo()!=null ||
           !locationUri.getPath().startsWith("/"+owner+"/"+repo+"/") ||
           locationUri.getRawQuery()!=null || locationUri.getRawFragment()!=null) {
            if(response.body() instanceof InputStream body) body.close();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Unsafe GitHub redirect");
        }
        if(response.body() instanceof InputStream body) body.close();
        HttpResponse<InputStream> archive=get(locationUri);
        if(archive.statusCode()!=200) {
            archive.body().close();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub archive unavailable");
        }
        return archive.body();
    }

    private static void validate(GithubRequest ref) {
        if(ref==null || ref.owner()==null || ref.repository()==null || ref.commitSha()==null ||
           !ref.owner().matches("[A-Za-z0-9-]{1,39}") ||
           !ref.repository().matches("[A-Za-z0-9_.-]{1,100}") ||
           ref.repository().equals(".") || ref.repository().equals("..") ||
           !ref.commitSha().matches("[a-fA-F0-9]{40}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Use owner, repository and a full 40-character immutable commit SHA");
    }
}
