package com.enterprise.codeintelligence.modules.identity.api;

import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity")
public class IdentityController {

    @GetMapping("/me")
    public ResponseEntity<IdentityProfile> me(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken bearer) {
            Map<String, Object> attributes = bearer.getToken().getClaims();
            return noStore(new IdentityProfile(bearer.getToken().getSubject(),
                    preferredName(attributes, bearer.getToken().getSubject()),
                    stringValue(attributes.get("email")), "jwt"));
        }
        if (authentication instanceof OAuth2AuthenticationToken login
                && login.getPrincipal() instanceof OidcUser oidc) {
            return noStore(new IdentityProfile(oidc.getSubject(),
                    preferredName(oidc.getClaims(), oidc.getSubject()),
                    oidc.getEmail(), "oidc-session"));
        }
        // Never expose user attributes from untrusted/custom Authentication types.
        return ResponseEntity.status(403).cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/csrf")
    public ResponseEntity<Map<String, String>> csrf(CsrfToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("headerName", token.getHeaderName(), "token", token.getToken()));
    }

    private static String preferredName(Map<String, ?> attributes, String fallback) {
        String value = stringValue(attributes.get("name"));
        if (value == null) {
            value = stringValue(attributes.get("preferred_username"));
        }
        return value != null ? value : fallback;
    }

    private static String stringValue(Object value) {
        return value instanceof String text && !text.isBlank() ? text : null;
    }

    private static <T> ResponseEntity<T> noStore(T value) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);
    }
}
