package com.enterprise.codeintelligence.modules.javaanalysis.api;

import com.enterprise.codeintelligence.modules.javaanalysis.api.JavaAnalysisDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.api.CoverageDtos.CoverageView;
import com.enterprise.codeintelligence.modules.javaanalysis.application.JavaAnalysisService;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/java-analysis")
public class JavaAnalysisController {
    private final JavaAnalysisService service;
    public JavaAnalysisController(JavaAnalysisService service){this.service=service;}

    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public RunView start(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @RequestBody StartRequest body,Authentication actor) throws IOException {
        return service.start(actor,orgId,projectId,body);
    }
    @GetMapping("/runs")
    public List<RunView> runs(@PathVariable UUID orgId,@PathVariable UUID projectId,
        Authentication actor) {
        return service.runs(actor,orgId,projectId);
    }
    @GetMapping("/runs/{runId}/coverage")
    public CoverageView coverage(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @PathVariable UUID runId,Authentication actor){
        return service.coverage(actor,orgId,projectId,runId);
    }
    @GetMapping("/runs/{runId}/findings")
    public List<FindingView> findings(@PathVariable UUID orgId,@PathVariable UUID projectId,
        @PathVariable UUID runId,Authentication actor) {
        return service.findings(actor,orgId,projectId,runId);
    }
}
