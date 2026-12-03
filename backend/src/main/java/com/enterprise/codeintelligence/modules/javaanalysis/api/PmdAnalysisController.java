package com.enterprise.codeintelligence.modules.javaanalysis.api;

import com.enterprise.codeintelligence.modules.javaanalysis.api.PmdDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.application.PmdAnalysisService;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/java-analysis/pmd")
public class PmdAnalysisController {
    private final PmdAnalysisService service;
    public PmdAnalysisController(PmdAnalysisService service){this.service=service;}
    public record StartPmdRequest(UUID snapshotId){}
    @GetMapping("/config")
    public PmdAnalysisService.Config config(@PathVariable UUID orgId,
        @PathVariable UUID projectId,Authentication actor){
        return service.config(actor,orgId,projectId);
    }
    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public PmdRun start(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @RequestBody StartPmdRequest request,Authentication actor)throws IOException{
        return service.start(actor,orgId,projectId,
            request==null?null:request.snapshotId());
    }
    @GetMapping("/runs")
    public List<PmdRun> runs(@PathVariable UUID orgId,@PathVariable UUID projectId,
        Authentication actor){
        return service.runs(actor,orgId,projectId);
    }
    @GetMapping("/runs/{runId}/findings")
    public List<PmdFinding> findings(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @PathVariable UUID runId,Authentication actor){
        return service.findings(actor,orgId,projectId,runId);
    }
}
