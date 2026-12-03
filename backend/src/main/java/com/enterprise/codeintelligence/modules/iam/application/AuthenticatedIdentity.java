package com.enterprise.codeintelligence.modules.iam.application;

import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class AuthenticatedIdentity {
    public IdentityKey resolve(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        if (authentication instanceof JwtAuthenticationToken bearer) {
            var jwt = bearer.getToken();
            if (jwt.getIssuer() != null && jwt.getSubject() != null) {
                return new IdentityKey(jwt.getIssuer().toString(), jwt.getSubject());
            }
        }
        if (authentication instanceof OAuth2AuthenticationToken session
                && session.getPrincipal() instanceof OidcUser user
                && user.getIdToken() != null && user.getIdToken().getIssuer() != null) {
            return new IdentityKey(user.getIdToken().getIssuer().toString(), user.getSubject());
        }
        // Never trust a username or unverified browser-supplied role claims.
        return null;
    }
}
