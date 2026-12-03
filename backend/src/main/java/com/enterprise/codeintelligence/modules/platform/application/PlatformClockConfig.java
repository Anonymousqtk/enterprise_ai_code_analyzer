package com.enterprise.codeintelligence.modules.platform.application;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PlatformClockConfig {

    @Bean
    public Clock platformClock() {
        return Clock.systemUTC();
    }
}
