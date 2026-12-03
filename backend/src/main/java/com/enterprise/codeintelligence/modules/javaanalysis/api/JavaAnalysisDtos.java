package com.enterprise.codeintelligence.modules.javaanalysis.api;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class JavaAnalysisDtos {
    private JavaAnalysisDtos() {}
    public record StartRequest(UUID snapshotId,UUID policyProfileId,int policyVersion) {}
    public record RunView(UUID id,UUID snapshotId,UUID policyProfileId,int policyVersion,
        String sourceSha256,String analyzerVersion,String status,int javaFiles,
        int scannedFiles,int skippedFiles,int findingCount,OffsetDateTime createdAt) {}
    public record FindingView(UUID id,String ruleCode,int ruleVersion,String severity,
        String path,int lineNumber,String description,String evidenceKind,String confidence) {}
}
