package com.enterprise.codeintelligence.modules.iam.application;

import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.iam.infrastructure.IamJdbcRepository;
import com.enterprise.codeintelligence.modules.iam.infrastructure.IamJdbcRepository.MembershipView;
import com.enterprise.codeintelligence.modules.iam.infrastructure.IamJdbcRepository.RolePermission;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class IamService {
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;
    private final IamJdbcRepository repository;
    private final JdbcTemplate jdbc;

    public IamService(AuthorizationGate gate, AuthenticatedIdentity identity,
                      IamJdbcRepository repository, JdbcTemplate jdbc) {
        this.gate = gate;
        this.identity = identity;
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<RolePermission> matrix(Authentication actor, UUID org) {
        gate.require(actor, org, null, "role:read");
        return repository.matrix();
    }

    @Transactional(readOnly = true)
    public List<MembershipView> memberships(Authentication actor, UUID org) {
        gate.require(actor, org, null, "role:read");
        return repository.memberships(org);
    }

    @Transactional(readOnly = true)
    public boolean projectAccess(Authentication actor, UUID org, UUID project) {
        gate.require(actor, org, project, "project:read");
        return true;
    }

    @Transactional
    public long grant(Authentication actor, UUID org, Assignment request) {
        gate.require(actor, org, null, "role:assign");
        if (request == null || request.issuer() == null || request.issuer().isBlank()
                || request.subject() == null || request.subject().isBlank()
                || request.roleCode() == null || request.roleCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Issuer, subject and roleCode required");
        }
        if (!repository.roleExists(request.roleCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported role");
        }
        IdentityKey subject = new IdentityKey(request.issuer(), request.subject());
        try {
            long id = repository.upsertMembership(org, subject, request.projectId(), request.roleCode());
            audit(actor, org, "GRANT_ROLE", id);
            return id;
        } catch (IllegalArgumentException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, failure.getMessage(), failure);
        }
    }

    @Transactional
    public void revoke(Authentication actor, UUID org, long membershipId) {
        gate.require(actor, org, null, "role:assign");
        // Serialize membership revocations per organization to preserve at least one owner.
        jdbc.queryForObject("select id from iam_organization where id=? for update",
                (rs, row) -> rs.getObject(1, UUID.class), org);
        try {
            if (repository.revokeMembership(org, membershipId) == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Membership not found");
            }
        } catch (IllegalStateException failure) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, failure.getMessage(), failure);
        }
        audit(actor, org, "REVOKE_ROLE", membershipId);
    }

    private void audit(Authentication actor, UUID org, String action, long membershipId) {
        IdentityKey key = identity.resolve(actor);
        if (key == null) {
            throw new IllegalStateException("Authenticated issuer/subject is required");
        }
        jdbc.update("""
            insert into iam_audit_log
              (organization_id,actor_issuer,actor_subject,action,membership_id)
            values (?,?,?,?,?)
            """, org, key.issuer(), key.subject(), action, membershipId);
    }

    public record Assignment(String issuer, String subject, String roleCode, UUID projectId) {}
}
