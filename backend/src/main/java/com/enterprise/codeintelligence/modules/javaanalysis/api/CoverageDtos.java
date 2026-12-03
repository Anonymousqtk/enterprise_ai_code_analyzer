package com.enterprise.codeintelligence.modules.javaanalysis.api;

import java.util.List;
import java.util.UUID;

public final class CoverageDtos {
    private CoverageDtos() {}
    public record FileCoverage(String path,String status) {}
    public record RuleCoverage(String ruleCode,int ruleVersion,String status) {}
    public record CoverageView(UUID runId,String verification,int totalSnapshotFiles,
        int nonJavaFiles,int expectedJavaFiles,
        int scannedFiles,int skippedFiles,int enabledRules,int executedRules,
        int unsupportedRules,List<FileCoverage> files,List<RuleCoverage> rules,
        List<String> limitations) {}
}
