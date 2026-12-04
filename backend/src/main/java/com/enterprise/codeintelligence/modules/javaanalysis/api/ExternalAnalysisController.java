package com.enterprise.codeintelligence.modules.javaanalysis.api;

import com.enterprise.codeintelligence.modules.javaanalysis.application.ExternalAnalysisService;
import com.enterprise.codeintelligence.modules.javaanalysis.infrastructure.ExternalEvidenceRepository;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/java-analysis/external-engines/{engineId}")
public class ExternalAnalysisController {
    private final ExternalAnalysisService service;
    public ExternalAnalysisController(ExternalAnalysisService service){this.service=service;}
    public record SyncRequest(UUID snapshotId){}
    @GetMapping("/config")
    public ExternalAnalysisService.Config config(@PathVariable UUID orgId,
        @PathVariable UUID projectId,@PathVariable String engineId,Authentication actor){
        return service.config(actor,orgId,projectId,engineId);
    }
    @GetMapping("/runs")
    public List<ExternalEvidenceRepository.Run> runs(@PathVariable UUID orgId,
        @PathVariable UUID projectId,@PathVariable String engineId,Authentication actor){
        return service.runs(actor,orgId,projectId,engineId);
    }
    @GetMapping("/runs/{runId}/findings")
    public List<ExternalEvidenceRepository.Finding> findings(@PathVariable UUID orgId,
        @PathVariable UUID projectId,@PathVariable String engineId,
        @PathVariable UUID runId,Authentication actor){
        return service.findings(actor,orgId,projectId,engineId,runId);
    }
    @PostMapping("/sync")
    @ResponseStatus(HttpStatus.CREATED)
    public ExternalEvidenceRepository.Run sync(@PathVariable UUID orgId,
        @PathVariable UUID projectId,@PathVariable String engineId,
        @RequestBody SyncRequest request,Authentication actor){
        if(!"sonarqube".equals(engineId))throw new IllegalArgumentException("SYNC_NOT_SUPPORTED");
        return service.syncSonar(actor,orgId,projectId,
            request==null?null:request.snapshotId());
    }
    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public ExternalEvidenceRepository.Run scan(@PathVariable UUID orgId,
        @PathVariable UUID projectId,@PathVariable String engineId,
        @RequestBody SyncRequest request,Authentication actor){
        if(!"dependency-check".equals(engineId))
            throw new org.springframework.web.server.ResponseStatusException(
                HttpStatus.NOT_FOUND,"WORKER_NOT_AVAILABLE");
        return service.scanDependency(actor,orgId,projectId,
            request==null?null:request.snapshotId());
    }
    @PostMapping(path="/imports",consumes="application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public ExternalEvidenceRepository.Run importReport(@PathVariable UUID orgId,
        @PathVariable UUID projectId,@PathVariable String engineId,
        @RequestParam UUID snapshotId,@RequestBody String json,Authentication actor){
        if(!"dependency-check".equals(engineId))
            throw new IllegalArgumentException("IMPORT_NOT_SUPPORTED");
        return service.importDependency(actor,orgId,projectId,snapshotId,json);
    }
}
