package com.enterprise.codeintelligence.modules.javaanalysis.api;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class PmdDtos {
    private PmdDtos(){}
    public record PmdRun(UUID id,UUID snapshotId,String snapshotSha256,String status,
        String engineVersion,String engineImage,int javaFiles,int examinedFiles,
        int findingCount,String errorReason,OffsetDateTime createdAt){}
    public record PmdFinding(UUID id,String ruleCode,String path,int lineNumber,
        int priority,String description,String evidenceKind){}
    public record PmdResult(PmdRun run,List<PmdFinding> findings){}
}
