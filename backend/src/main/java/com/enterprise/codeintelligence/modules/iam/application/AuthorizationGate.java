package com.enterprise.codeintelligence.modules.iam.application;

import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.iam.infrastructure.IamJdbcRepository;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service("authorizationGate")
@Profile("rbac")
public class AuthorizationGate {
    private final AuthenticatedIdentity identity;
    private final IamJdbcRepository repository;

    public AuthorizationGate(AuthenticatedIdentity identity, IamJdbcRepository repository) {
        this.identity = identity;
        this.repository = repository;
    }

    public boolean can(Authentication authentication, UUID org, UUID project, String permission) {
        IdentityKey subject = identity.resolve(authentication);
        if (subject == null || org == null || permission == null) {
            return false;
        }
        // project:read requires a concrete project. project:manage manages the
        // organization's project registry and therefore requires org-level scope.
        boolean projectScopedRead = "project:read".equals(permission) || "source:import".equals(permission)
            || "plugin:run".equals(permission) || "policy:manage".equals(permission);
        if (projectScopedRead != (project != null)) {
            return false;
        }
        return repository.hasPermission(subject, org, project, permission);
    }

    public void require(Authentication authentication, UUID org, UUID project, String permission) {
        if (!can(authentication, org, project, permission)) {
            throw new AccessDeniedException("Not authorized for requested scope");
        }
    }
}
