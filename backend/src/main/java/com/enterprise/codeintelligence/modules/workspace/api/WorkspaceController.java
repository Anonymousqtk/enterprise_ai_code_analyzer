package com.enterprise.codeintelligence.modules.workspace.api;

import com.enterprise.codeintelligence.modules.workspace.api.WorkspaceDtos.*;
import com.enterprise.codeintelligence.modules.workspace.application.WorkspaceService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1")
public class WorkspaceController {
    private final WorkspaceService service;
    public WorkspaceController(WorkspaceService service) {this.service=service;}

    @GetMapping("/organizations")
    public List<OrganizationView> mine(Authentication actor) {
        return service.myOrganizations(actor);
    }

    @GetMapping("/organizations/{orgId}")
    public OrganizationView organization(@PathVariable UUID orgId,Authentication actor) {
        return service.organization(actor,orgId);
    }

    @PutMapping("/organizations/{orgId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@PathVariable UUID orgId,@RequestBody OrganizationUpdate input,
                       Authentication actor) {
        service.renameOrganization(actor,orgId,input);
    }

    @GetMapping("/organizations/{orgId}/projects")
    public List<ProjectView> projects(@PathVariable UUID orgId,Authentication actor) {
        return service.projects(actor,orgId);
    }

    @GetMapping("/organizations/{orgId}/projects/{projectId}")
    public ProjectView project(@PathVariable UUID orgId,@PathVariable UUID projectId,
                               Authentication actor) {
        return service.project(actor,orgId,projectId);
    }

    @PostMapping("/organizations/{orgId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,UUID> create(@PathVariable UUID orgId,@RequestBody ProjectCreate input,
                                   Authentication actor) {
        return Map.of("id",service.createProject(actor,orgId,input));
    }

    @PutMapping("/organizations/{orgId}/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable UUID orgId,@PathVariable UUID projectId,
                       @RequestBody ProjectUpdate input,Authentication actor) {
        service.updateProject(actor,orgId,projectId,input);
    }

    @DeleteMapping("/organizations/{orgId}/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID orgId,@PathVariable UUID projectId,
                          @RequestParam long expectedVersion,Authentication actor) {
        service.deactivateProject(actor,orgId,projectId,expectedVersion);
    }
}
