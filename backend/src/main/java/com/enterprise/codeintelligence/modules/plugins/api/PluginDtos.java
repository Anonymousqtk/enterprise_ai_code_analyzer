package com.enterprise.codeintelligence.modules.plugins.api;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class PluginDtos {
    private PluginDtos() {}
    public record PluginView(String id,String version,String displayName,
                             String capability,String coverageLanguage,
                             String trustState,boolean enabled) {}
    public record SandboxStatus(boolean enabled,boolean imagePinned,
                                String runtime,String networkPolicy,
                                String inputPolicy) {}
    public record RunView(UUID id,UUID snapshotId,String pluginId,String pluginVersion,
                          String indexedSha256,String status,String reason,int inputFiles,
                          int inputLines,int durationMs,OffsetDateTime createdAt) {}
}
