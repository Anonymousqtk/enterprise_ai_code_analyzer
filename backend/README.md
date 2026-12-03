# P02 Platform API and Identity & Authentication

Java 21, Maven, Spring Boot 4.0.10 and Spring Security 7. **P02 is an authentication foundation, not a production IAM service.**

## Default local mode (fail closed)
```bash
mvn -f backend/pom.xml clean verify
mvn -f backend/pom.xml spring-boot:run
curl -fsS http://127.0.0.1:8080/api/v1/platform/status
curl -fsS http://127.0.0.1:8080/actuator/health
curl -i http://127.0.0.1:8080/api/v1/identity/me
```
Without `oidc` profile, private profile endpoint must return HTTP 401, and CSRF-protected logout must not be usable anonymously. No demo passwords or bypass mode.

## Real OIDC / JWT mode
Requires trusted issuer, confidential web client credentials, API audience and redirect URLs configured in a legitimate IdP. See [auth flow](../docs/security/P02_AUTH_FLOW.md) for variables and endpoints. No credentials are committed. The session uses HttpOnly SameSite=Lax cookies and CSRF POST logout; **HTTPS + Secure cookie must be enabled for deployment**. Any bearer JWT must be validated against issuer, signature, expiry and API audience. The API returns a safe identity profile only, never an access or ID token.

```bash
# Provide environment values in a secure shell/secret manager first:
# OIDC_ISSUER_URI, OIDC_CLIENT_ID, OIDC_CLIENT_SECRET, OIDC_API_AUDIENCE
# APP_POST_LOGIN_URL and APP_POST_LOGOUT_URL optional for approved host
SPRING_PROFILES_ACTIVE=oidc mvn -f backend/pom.xml spring-boot:run
```

**P03 authorization is not included**: authenticated status alone does not grant business permissions. No user DB, no tenant boundary or project imports. Do not expose this app to untrusted public users before later security and infrastructure decisions.
