package com.enterprise.codeintelligence.modules.identity.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class IdentityControllerUnitTest {

    private final IdentityController controller = new IdentityController();

    @Test
    void jwtProfileReturnsSafeFieldsOnly() {
        Jwt jwt = Jwt.withTokenValue("sensitive-jwt-which-must-not-leak")
                .header("alg", "RS256")
                .subject("subject-123")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2027-01-01T00:00:00Z"))
                .claim("name", "Test User")
                .claim("email", "test@example.invalid")
                .build();
        var response = controller.me(new JwtAuthenticationToken(jwt));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(
                new IdentityProfile("subject-123", "Test User", "test@example.invalid", "jwt"));
        assertThat(response.getHeaders().getCacheControl()).contains("no-store");
        assertThat(response.getBody().toString()).doesNotContain("sensitive-jwt");
    }

    @Test
    void sessionIdentityUsesOnlyOidcClaims() {
        OidcUser principal = mock(OidcUser.class);
        when(principal.getSubject()).thenReturn("idp-subject");
        when(principal.getClaims()).thenReturn(Map.of("preferred_username", "developer"));
        when(principal.getEmail()).thenReturn("developer@example.invalid");
        OAuth2AuthenticationToken token =
                new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "enterprise");

        assertThat(controller.me(token).getBody()).isEqualTo(
                new IdentityProfile("idp-subject", "developer",
                        "developer@example.invalid", "oidc-session"));
    }
}
