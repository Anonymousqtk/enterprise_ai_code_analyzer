package com.enterprise.codeintelligence.modules.explorer.api;

import com.enterprise.codeintelligence.modules.explorer.api.ExplorerDtos.IndexView;
import com.enterprise.codeintelligence.modules.explorer.application.SourceExplorerService;
import java.io.IOException;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/sources/{snapshotId}/explorer")
public class SourceExplorerController {
    private final SourceExplorerService service;
    public SourceExplorerController(SourceExplorerService service) {this.service=service;}

    @GetMapping
    public IndexView read(@PathVariable UUID orgId,@PathVariable UUID projectId,
                          @PathVariable UUID snapshotId,Authentication actor) {
        return service.read(actor,orgId,projectId,snapshotId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IndexView index(@PathVariable UUID orgId,@PathVariable UUID projectId,
                           @PathVariable UUID snapshotId,Authentication actor) throws IOException {
        return service.index(actor,orgId,projectId,snapshotId);
    }
}
