package com.enterprise.codeintelligence.modules.identity.application;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    @Bean
    @Profile("!oidc")
    SecurityFilterChain closedByDefault(HttpSecurity http) throws Exception {
        return common(http)
                .exceptionHandling(ex -> ex.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/v1/platform/status", "/actuator/health",
                                "/api/v1/identity/csrf").permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    @Profile("oidc")
    SecurityFilterChain oidcSecurity(
            HttpSecurity http,
            org.springframework.core.env.Environment environment,
            ClientRegistrationRepository registrations) throws Exception {
        String success = environment.getRequiredProperty("app.security.post-login-url");
        String logout = environment.getRequiredProperty("app.security.post-logout-url");
        OAuth2AuthorizationRequestResolver authorizationRequestResolver = pkceResolver(registrations);
        return common(http)
                .exceptionHandling(ex -> ex.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/v1/platform/status", "/actuator/health",
                                "/api/v1/identity/csrf").permitAll()
                        .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2Login(oauth -> oauth
                        .authorizationEndpoint(endpoint -> endpoint
                                .authorizationRequestResolver(authorizationRequestResolver))
                        .defaultSuccessUrl(success, true))
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .logout(logoutConfig -> logoutConfig
                        .logoutUrl("/api/v1/identity/logout")
                        .logoutSuccessUrl(logout)
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID"))
                .build();
    }

    private static OAuth2AuthorizationRequestResolver pkceResolver(
            ClientRegistrationRepository registrations) {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(
                registrations, "/oauth2/authorization");
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        return resolver;
    }

    private static HttpSecurity common(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.csrfTokenRepository(new HttpSessionCsrfTokenRepository()))
            .sessionManagement(session -> session.sessionFixation(fix -> fix.migrateSession()))
            .headers(headers -> headers
                    .frameOptions(frame -> frame.deny())
                    .contentTypeOptions(Customizer.withDefaults()));
        return http;
    }
}
