package com.enterprise.codeintelligence.modules.ingestion.api;

import com.enterprise.codeintelligence.modules.ingestion.api.IngestionDtos.*;
import com.enterprise.codeintelligence.modules.ingestion.application.IngestionService;
import com.enterprise.codeintelligence.modules.ingestion.domain.SourceGuard;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/sources")
public class IngestionController {
    @ExceptionHandler(SourceGuard.InvalidSourceException.class)
    public ProblemDetail invalidSource(SourceGuard.InvalidSourceException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,error.getReason());
    }

    private final IngestionService service;
    public IngestionController(IngestionService service) {this.service=service;}

    @GetMapping
    public List<SnapshotView> snapshots(@PathVariable UUID orgId,@PathVariable UUID projectId,
                                        Authentication actor) {
        return service.list(actor,orgId,projectId);
    }

    @PostMapping("/snippet")
    @ResponseStatus(HttpStatus.CREATED)
    public SnapshotView snippet(@PathVariable UUID orgId,@PathVariable UUID projectId,
                                @RequestBody SnippetRequest body,Authentication actor) throws IOException {
        service.requireImport(actor,orgId,projectId);
        return service.snippet(actor,orgId,projectId,body);
    }

    @PostMapping(path="/upload",consumes="multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public SnapshotView upload(@PathVariable UUID orgId,@PathVariable UUID projectId,
                               @RequestParam("file") MultipartFile upload,
                               Authentication actor) throws IOException {
        service.requireImport(actor,orgId,projectId);
        if(upload.getSize()>SourceGuard.MAX_BYTES||upload.isEmpty())
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Upload limit 20 MiB");
        String name=upload.getOriginalFilename();
        if(name==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"File name required");
        try(InputStream stream=upload.getInputStream()) {
            return name.toLowerCase(java.util.Locale.ROOT).endsWith(".zip")
                ? service.zip(actor,orgId,projectId,name,stream)
                : service.file(actor,orgId,projectId,name,stream);
        }
    }
    @PostMapping("/github")
    @ResponseStatus(HttpStatus.CREATED)
    public SnapshotView github(@PathVariable UUID orgId,@PathVariable UUID projectId,
                               @RequestBody GithubRequest request,Authentication actor)
                               throws IOException {
        return service.github(actor,orgId,projectId,request);
    }
}
