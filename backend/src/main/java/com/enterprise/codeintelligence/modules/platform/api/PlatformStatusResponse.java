package com.enterprise.codeintelligence.modules.platform.api;

import java.time.Instant;

public record PlatformStatusResponse(
        String application,
        String phase,
        String status,
        String environment,
        String version,
        Instant observedAt
) {
}
