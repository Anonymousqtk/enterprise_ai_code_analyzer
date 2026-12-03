# P02 identity & auth: two environments

## Local testing (recommended for this project)
Use [Windows guide](../guides/P02_LOCAL_LOGIN_WINDOWS.md). It builds a disposable local Keycloak realm/client/test-user with randomly generated credentials under gitignored `.local/keycloak/`, starts Keycloak with Docker, and sets all Spring OIDC env variables for you. No online IdP enrollment or manual client secret copying required.

## External provider (for later production-like verification)
Configure `SPRING_PROFILES_ACTIVE=oidc`, `OIDC_ISSUER_URI`, `OIDC_CLIENT_ID`, `OIDC_CLIENT_SECRET`, `OIDC_API_AUDIENCE` through trusted deployment secrets and registered redirect URI. Backend `application-oidc.yml` supports explicit `OIDC_REDIRECT_URI`; local choice is `http://127.0.0.1:8080/login/oauth2/code/enterprise`. Validate exact issuer, JWKS, client secret, audience and callback. Require HTTPS, Secure cookie, allowed redirect domains and session store before production.

## Protocol
Browser initiates `/oauth2/authorization/enterprise` → Spring Security starts Authorization Code with PKCE/nonce/state → Keycloak authenticates → callback `/login/oauth2/code/enterprise` on backend :8080 → backend holds tokens server-side in HttpSession → browser receives HttpOnly session cookie → frontend calls `GET /api/v1/identity/me` and renders profile → CSRF-protected POST `/api/v1/identity/logout` invalidates local session.

Bearer JWT resource-server authentication uses Spring Security signature, issuer, expiry and configured audience. P02 includes authentication only; P03 still needed for roles, resource and tenant checks. **Browser session and bearer token are distinct modes.**

## Current limitations
No default public account or hardcoded secret in repository. Local dev generated accounts are not for production. Real OIDC browser sign-in must be manually confirmed on the user's machine; CI smoke can validate IdP discovery without pretending a human login. Local logout does not revoke all SSO sessions; revocation and IdP RP-initiated logout remain future security work.
