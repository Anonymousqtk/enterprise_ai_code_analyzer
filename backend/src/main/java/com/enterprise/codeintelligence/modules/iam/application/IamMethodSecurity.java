package com.enterprise.codeintelligence.modules.iam.application;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@Configuration
@Profile("rbac")
@EnableMethodSecurity
public class IamMethodSecurity {
}
