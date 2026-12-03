package com.enterprise.codeintelligence.modules.policy.api;

import com.enterprise.codeintelligence.modules.policy.api.PolicyDtos.*;
import com.enterprise.codeintelligence.modules.policy.application.PolicyService;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/policies")
public class PolicyController {
    private final PolicyService service;
    public PolicyController(PolicyService service) { this.service=service; }

    @GetMapping("/rules")
    public List<RuleView> rules(@PathVariable UUID orgId,@PathVariable UUID projectId,
                                Authentication actor) {
        return service.rules(actor,orgId,projectId);
    }
    @GetMapping("/profiles")
    public List<ProfileView> profiles(@PathVariable UUID orgId,@PathVariable UUID projectId,
                                      Authentication actor) {
        return service.profiles(actor,orgId,projectId);
    }
    @PostMapping("/profiles")
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileView create(@PathVariable UUID orgId,@PathVariable UUID projectId,
            @RequestBody ProfileCreate body,Authentication actor) {
        return service.create(actor,orgId,projectId,body);
    }
    @PutMapping("/profiles/{profileId}")
    public ProfileView update(@PathVariable UUID orgId,@PathVariable UUID projectId,
            @PathVariable UUID profileId,@RequestBody ProfileUpdate body,Authentication actor) {
        return service.update(actor,orgId,projectId,profileId,body);
    }
    @GetMapping("/profiles/{profileId}/revisions")
    public List<RevisionView> revisions(@PathVariable UUID orgId,@PathVariable UUID projectId,
            @PathVariable UUID profileId,Authentication actor) {
        return service.revisions(actor,orgId,projectId,profileId);
    }
}
