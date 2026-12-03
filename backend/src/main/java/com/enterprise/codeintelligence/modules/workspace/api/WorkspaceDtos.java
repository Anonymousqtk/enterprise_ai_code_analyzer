package com.enterprise.codeintelligence.modules.workspace.api;

import java.util.UUID;

public final class WorkspaceDtos {
    private WorkspaceDtos() {}
    public record OrganizationView(UUID id,String name,long version) {}
    public record OrganizationUpdate(String name,long expectedVersion) {}
    public record ProjectView(UUID id,UUID organizationId,String name,
                              String description,long version) {}
    public record ProjectCreate(String name,String description) {}
    public record ProjectUpdate(String name,String description,long expectedVersion) {}
}
