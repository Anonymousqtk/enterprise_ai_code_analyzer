package com.enterprise.codeintelligence.modules.javaanalysis.api;

import com.enterprise.codeintelligence.modules.javaanalysis.api.SourceEngineDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.application.SourceEngineAnalysisService;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/java-analysis/source-engines/{engineId}")
public class SourceEngineAnalysisController {
    private final SourceEngineAnalysisService service;
    public SourceEngineAnalysisController(SourceEngineAnalysisService service){
        this.service=service;
    }
    public record StartRequest(UUID snapshotId){}
    @GetMapping("/config")
    public Config config(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @PathVariable String engineId,Authentication actor){
        return service.config(actor,orgId,projectId,engineId);
    }
    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public Run start(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @PathVariable String engineId,@RequestBody StartRequest request,
        Authentication actor)throws IOException{
        return service.start(actor,orgId,projectId,engineId,
            request==null?null:request.snapshotId());
    }
    @GetMapping("/runs")
    public List<Run> runs(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @PathVariable String engineId,Authentication actor){
        return service.runs(actor,orgId,projectId,engineId);
    }
    @GetMapping("/runs/{runId}/findings")
    public List<Finding> findings(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @PathVariable String engineId,@PathVariable UUID runId,Authentication actor){
        return service.findings(actor,orgId,projectId,engineId,runId);
    }
}
