package com.enterprise.codeintelligence.modules.plugins.api;

import com.enterprise.codeintelligence.modules.plugins.api.PluginDtos.*;
import com.enterprise.codeintelligence.modules.plugins.application.PluginService;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/projects/{projectId}/plugins")
public class PluginController {
    private final PluginService service;
    public PluginController(PluginService service){this.service=service;}

    @GetMapping
    public List<PluginView> plugins(@PathVariable UUID orgId,@PathVariable UUID projectId,
                                    Authentication actor){
        return service.registry(actor,orgId,projectId);
    }
    @GetMapping("/sandbox")
    public SandboxStatus sandbox(@PathVariable UUID orgId,@PathVariable UUID projectId,
                                 Authentication actor){
        return service.status(actor,orgId,projectId);
    }
    @GetMapping("/runs")
    public List<RunView> runs(@PathVariable UUID orgId,@PathVariable UUID projectId,
                              Authentication actor){
        return service.runs(actor,orgId,projectId);
    }
    @PostMapping("/{pluginId}/runs/{snapshotId}")
    @ResponseStatus(HttpStatus.CREATED)
    public RunView execute(@PathVariable UUID orgId,@PathVariable UUID projectId,
                            @PathVariable String pluginId,@PathVariable UUID snapshotId,
                            Authentication actor){
        return service.run(actor,orgId,projectId,snapshotId,pluginId);
    }
}
