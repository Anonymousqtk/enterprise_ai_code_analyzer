package com.enterprise.codeintelligence.modules.javaanalysis.api;
import java.time.OffsetDateTime;
import java.util.UUID;
public final class SourceEngineDtos {
    private SourceEngineDtos(){}
    public record Config(boolean enabled,boolean ready,String reasonCode,String nextStep,
        String limitation){}
    public record Run(UUID id,UUID snapshotId,String snapshotSha256,String engineId,
        String engineVersion,String status,int javaFiles,int evidenceFiles,int findingCount,
        String failureReason,OffsetDateTime createdAt){}
    public record Finding(UUID id,String ruleCode,String path,int lineNumber,int priority,
        String description,String evidenceKind){}
    public record Signal(String rule,String path,int line,int priority,String kind){}
}
