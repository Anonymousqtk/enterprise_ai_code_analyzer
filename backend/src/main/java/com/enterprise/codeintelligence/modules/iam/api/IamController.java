package com.enterprise.codeintelligence.modules.iam.api;

import com.enterprise.codeintelligence.modules.iam.application.IamService;
import com.enterprise.codeintelligence.modules.iam.application.IamService.Assignment;
import com.enterprise.codeintelligence.modules.iam.infrastructure.IamJdbcRepository.MembershipView;
import com.enterprise.codeintelligence.modules.iam.infrastructure.IamJdbcRepository.RolePermission;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}")
public class IamController {
    private final IamService service;

    public IamController(IamService service) {
        this.service = service;
    }

    @GetMapping("/permissions/matrix")
    @PreAuthorize("@authorizationGate.can(authentication, #orgId, null, 'role:read')")
    public List<RolePermission> matrix(@PathVariable UUID orgId, Authentication actor) {
        return service.matrix(actor, orgId);
    }

    @GetMapping("/memberships")
    @PreAuthorize("@authorizationGate.can(authentication, #orgId, null, 'role:read')")
    public List<MembershipView> memberships(@PathVariable UUID orgId, Authentication actor) {
        return service.memberships(actor, orgId);
    }

    @GetMapping("/projects/{projectId}/access")
    @PreAuthorize("@authorizationGate.can(authentication, #orgId, #projectId, 'project:read')")
    public Map<String, Object> projectAccess(@PathVariable UUID orgId, @PathVariable UUID projectId,
                                              Authentication actor) {
        service.projectAccess(actor, orgId, projectId);
        return Map.of("organizationId", orgId, "projectId", projectId, "authorized", true);
    }

    @PostMapping("/memberships")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@authorizationGate.can(authentication, #orgId, null, 'role:assign')")
    public Map<String, Long> grant(@PathVariable UUID orgId, @RequestBody Assignment request,
                                    Authentication actor) {
        return Map.of("membershipId", service.grant(actor, orgId, request));
    }

    @DeleteMapping("/memberships/{membershipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@authorizationGate.can(authentication, #orgId, null, 'role:assign')")
    public void revoke(@PathVariable UUID orgId, @PathVariable long membershipId,
                       Authentication actor) {
        service.revoke(actor, orgId, membershipId);
    }
}
