package com.enterprise.codeintelligence.modules.workspace.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.workspace.api.WorkspaceDtos.*;
import com.enterprise.codeintelligence.modules.workspace.infrastructure.WorkspaceRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class WorkspaceService {
    private final WorkspaceRepository repository;
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;

    public WorkspaceService(WorkspaceRepository repository,AuthorizationGate gate,
                            AuthenticatedIdentity identity) {
        this.repository=repository;this.gate=gate;this.identity=identity;
    }

    @Transactional(readOnly=true)
    public List<OrganizationView> myOrganizations(Authentication actor) {
        IdentityKey user=identity.resolve(actor);
        if(user==null) throw new org.springframework.security.access.AccessDeniedException(
            "Verified OIDC/JWT issuer and subject are required");
        return repository.organizations(user);
    }

    @Transactional(readOnly=true)
    public OrganizationView organization(Authentication actor,UUID org) {
        gate.require(actor,org,null,"organization:read");
        return repository.organization(org).stream().findFirst()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Organization not found"));
    }

    @Transactional(readOnly=true)
    public List<ProjectView> projects(Authentication actor,UUID org) {
        gate.require(actor,org,null,"organization:read");
        return repository.projects(org);
    }

    @Transactional(readOnly=true)
    public ProjectView project(Authentication actor,UUID org,UUID project) {
        gate.require(actor,org,project,"project:read");
        return repository.project(org,project).stream().findFirst()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found"));
    }

    @Transactional
    public void renameOrganization(Authentication actor,UUID org,OrganizationUpdate input) {
        gate.require(actor,org,null,"organization:manage");
        if(input==null||input.expectedVersion()<0) throw bad("Valid version required");
        validName(input.name()); 
        if(repository.updateOrganization(org,input.name().trim(),input.expectedVersion())!=1)
            throw conflict();
        audit(actor,org,"UPDATE_ORGANIZATION",org);
    }

    @Transactional
    public UUID createProject(Authentication actor,UUID org,ProjectCreate input) {
        gate.require(actor,org,null,"project:manage");
        if(input==null) throw bad("Project required");
        validName(input.name());validDescription(input.description());
        UUID id=repository.createProject(org,input.name().trim(),input.description());
        if(id==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Organization not found");
        audit(actor,org,"CREATE_PROJECT",id);
        return id;
    }

    @Transactional
    public void updateProject(Authentication actor,UUID org,UUID project,ProjectUpdate input) {
        gate.require(actor,org,null,"project:manage");
        if(input==null || input.expectedVersion()<0) throw bad("Valid version required");
        validName(input.name());validDescription(input.description());
        if(repository.updateProject(org,project,input.name().trim(),
                input.description(),input.expectedVersion())!=1) throw conflict();
        audit(actor,org,"UPDATE_PROJECT",project);
    }

    @Transactional
    public void deactivateProject(Authentication actor,UUID org,UUID project,long version) {
        gate.require(actor,org,null,"project:manage");
        if(version<0) throw bad("Valid expectedVersion required");
        if(repository.deactivateProject(org,project,version)!=1) throw conflict();
        audit(actor,org,"DEACTIVATE_PROJECT",project);
    }

    private void audit(Authentication actor,UUID org,String action,UUID entity) {
        IdentityKey key=identity.resolve(actor);
        if(key==null) throw new IllegalStateException("Unverified actor");
        repository.audit(org,key,action,entity);
    }

    private static void validName(String name) {
        if(name==null||name.isBlank()||name.trim().length()>160)
            throw bad("Name must be nonblank and at most 160 characters");
    }
    private static void validDescription(String description) {
        if(description!=null&&description.length()>500) throw bad("Description max 500");
    }
    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);
    }
    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT,
            "Resource changed, deactivated or version is stale");
    }
}
