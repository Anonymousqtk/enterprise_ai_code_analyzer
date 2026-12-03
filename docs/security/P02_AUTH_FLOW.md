# P02 Identity & Authentication — implementable contract

## Scope
P02 implements an OIDC browser login BFF-style session and a bearer JWT resource-server mode with issuer/audience validation. **P03** performs business authority, role management and object/tenant authorization. Do not mistake an authenticated user for an authorized user.

## Runtime modes
- Default profile: fail closed. Public GET `/api/v1/platform/status`, `/actuator/health`, `/api/v1/identity/csrf`; all other paths denied. OIDC dependencies alone never enable login.
- `SPRING_PROFILES_ACTIVE=oidc`: requires configured OIDC provider discovery, client id/secret, issuer and **API audience**. A valid IdP and credentials are required; placeholders are not functional.
- Session mode: OIDC authorization-code redirect, state and nonce managed by Spring Security, with PKCE explicitly requested; tokens remain on server. Browser gets HttpOnly SameSite=Lax JSESSIONID, use HTTPS and Secure cookies in deployment.
- Bearer mode: Spring Security JWT verification with issuer, signature, expiry and configured `aud` validation. Do not accept unverified JWT decode or homemade token signing.
- Logout: POST `/api/v1/identity/logout` with `X-CSRF-TOKEN`, invalidates local session and cookie. This is **local logout only**; global IdP single logout/revocation is not claimed.

## Endpoints
| Method | Route | Mode | Output |
|---|---|---|---|
| GET | `/api/v1/identity/csrf` | public | short CSRF header/token, no-store |
| GET | `/api/v1/identity/me` | authenticated session or bearer | subject, displayName, optional email, source; no tokens |
| POST | `/api/v1/identity/logout` | session + CSRF | 302 to configured post-logout URL |
| GET | `/oauth2/authorization/enterprise` | OIDC configured | redirect to trusted IdP |
| GET | `/login/oauth2/code/enterprise` | OIDC configured | code callback; Spring Security processes token exchange |

## Why no local password database
Identity stays at a trusted external provider, not an insecure in-app password table. No test-mode bypass, baked-in passwords, mock user in production or static JWT keys. No real user login can be demonstrated until an authorized IdP configuration is provided.

## Dev provider setup
Create a confidential web OIDC client at your chosen IdP. When initiating login from the Vite UI at `http://127.0.0.1:5173`, the forwarded host determines Spring Security `{baseUrl}`; register `http://127.0.0.1:5173/login/oauth2/code/enterprise` in the IdP. If initiating directly at backend `:8080`, separately register `http://127.0.0.1:8080/login/oauth2/code/enterprise`. Allow only explicitly registered localhost callbacks for development; configure and verify trusted proxy/forwarded headers in production. Configure `OIDC_ISSUER_URI`, `OIDC_CLIENT_ID`, `OIDC_CLIENT_SECRET`, `OIDC_API_AUDIENCE`, `SPRING_PROFILES_ACTIVE=oidc`. Run Spring Boot on :8080, Vite on :5173. Vite forwards `/api`, `/oauth2`, `/login/oauth2` and logout routes to backend. Application login link starts a real IdP redirect.

## Security review before production
Tenant-user mapping, authorization policy, IdP trust boundary, forwarding headers/trusted proxy hosts, session store and revocation, OIDC logout propagation, cookie HTTPS, CSRF client contract, bearer audience, redirect URL allowlist, IdP availability and security events. P02 CI tests do not certify these as production secure.
