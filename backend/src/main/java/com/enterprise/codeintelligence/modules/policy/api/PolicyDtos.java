package com.enterprise.codeintelligence.modules.policy.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class PolicyDtos {
    private PolicyDtos() {}
    public record RuleView(String code,String title,String category,String language,
                           String defaultSeverity,String description,int ruleVersion) {}
    public record RuleChoice(String ruleCode,boolean enabled,String severity) {}
    public record ProfileView(UUID id,String name,int currentVersion,
                              OffsetDateTime createdAt,List<RuleChoice> rules) {}
    public record RevisionView(UUID id,int version,OffsetDateTime createdAt,
                               List<RuleChoice> rules) {}
    public record ProfileCreate(String name,List<RuleChoice> rules) {}
    public record ProfileUpdate(int expectedVersion,List<RuleChoice> rules) {}
}
