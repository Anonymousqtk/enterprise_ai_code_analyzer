# P02 Application Dashboard + Identity & Login

React 19 + TypeScript strict + Vite 8. Reuses the P01 shell, API client architecture and design tokens. The new identity screen is backed by `GET /api/v1/identity/me` and OIDC redirect; there is **no fake signed-in account**.

## Run locally
Start the backend and UI in separate terminals from the repository root:
```bash
mvn -f backend/pom.xml spring-boot:run
# second terminal:
npm ci --prefix frontend
npm run --prefix frontend dev
```
Open `http://127.0.0.1:5173/#identity` for login; dashboard at `http://127.0.0.1:5173/`.

By default the backend is fail-closed and identity page shows "Not authenticated". For a real IdP login, set `SPRING_PROFILES_ACTIVE=oidc`, valid environment secrets, issuer/audience and registered callback URL as described in [P02 auth flow](../docs/security/P02_AUTH_FLOW.md). Vite proxies `/oauth2`, `/login/oauth2` and `/api` to the server.

```bash
mvn -f backend/pom.xml clean verify
npm run --prefix frontend check
npm run --prefix frontend test
python scripts/quality/p02_browser_smoke.py
```
Browser smoke needs backend jar already packaged, Chrome/Chromium and free ports; it tests anonymous identity UI, 401 profile, CSRF token and P01 regression. Provider login is **not tested** unless an authorized IdP is configured. No browser token storage or local password forms.
