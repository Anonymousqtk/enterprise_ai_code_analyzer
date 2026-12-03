package com.enterprise.codeintelligence.modules.platform.api;

import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform")
public class PlatformStatusController {

    private final Clock clock;
    private final String environment;

    public PlatformStatusController(
            Clock clock,
            @Value("${spring.profiles.active:default}") String environment
    ) {
        this.clock = clock;
        this.environment = environment;
    }

    @GetMapping("/status")
    public PlatformStatusResponse getStatus() {
        return new PlatformStatusResponse(
                "Enterprise AI Code Intelligence",
                "P04",
                "FOUNDATION_READY",
                environment,
                "0.4.0",
                Instant.now(clock)
        );
    }
}
