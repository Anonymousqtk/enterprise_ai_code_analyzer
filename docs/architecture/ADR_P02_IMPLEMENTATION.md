# P02 provisional identity implementation decision

Status: **engineering implementation selected following user's P01 acceptance**, not production IdP/security approval.

Choose Spring Security 7 via Spring Boot 4 managed dependencies, external OIDC Authorization Code server login, server-held HttpOnly session and CSRF protection, with optional Bearer JWT resource-server authentication. OIDC provider issuer, client credentials, audience and allowed post-login redirect come exclusively from trusted runtime configuration.

Default profile is **fail closed**: status/health/csrf public, identity and future API routes inaccessible until OIDC explicitly enabled. No local passwords or token issuance. JWT audience validation is configured through Boot properties, source credentials are not committed. Current frontend does not store access or ID tokens.

P03 defines role/authority assignments and object-level tenant checks; P02 authentication alone cannot authorize importing source or managing projects. Production acceptance requires trusted reverse proxy, HTTPS/Secure cookies, session fixation review, IdP logout integration decision, audit requirements, signed token negative tests and external IdP E2E test.

Architecture refs: [Spring Security OAuth2](https://docs.spring.io/spring-security/reference/servlet/oauth2/), [Spring Boot 4 security](https://docs.spring.io/spring-boot/4.0/reference/web/spring-security.html).
