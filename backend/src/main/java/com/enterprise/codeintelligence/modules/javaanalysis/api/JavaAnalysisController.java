package com.enterprise.codeintelligence.modules.javaanalysis.api;

import com.enterprise.codeintelligence.modules.javaanalysis.api.JavaAnalysisDtos.*;
import com.enterprise.codeintelligence.modules.javaanalysis.api.CoverageDtos.CoverageView;
import com.enterprise.codeintelligence.modules.javaanalysis.application.JavaAnalysisService;
import com.enterprise.codeintelligence.modules.javaanalysis.application.JavaEngineCapabilityService;
import com.enterprise.codeintelligence.modules.javaanalysis.application.JavaFindingContextService;
import tools.jackson.databind.JsonNode;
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
    private final JavaEngineCapabilityService engines;
    private final JavaFindingContextService contexts;
    public JavaAnalysisController(JavaAnalysisService service,JavaEngineCapabilityService engines,
        JavaFindingContextService contexts){
        this.service=service;this.engines=engines;this.contexts=contexts;
    }
    @GetMapping("/remediation/source-context")
    public JavaFindingContextService.Context sourceContext(@PathVariable UUID orgId,
        @PathVariable UUID projectId,@RequestParam String engine,
        @RequestParam UUID runId,@RequestParam UUID findingId,Authentication actor)throws IOException{
        return contexts.find(actor,orgId,projectId,engine,runId,findingId);
    }
    @GetMapping("/capabilities")
    public JsonNode capabilities(@PathVariable UUID orgId,@PathVariable UUID projectId,
        Authentication actor){
        return engines.view(actor,orgId,projectId);
    }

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
