# P01 Application Dashboard

React 19 + TypeScript strict + Vite 8. This is a real API client: a stopped backend results in a visible Offline state; future analyzer metrics are never simulated.

## Start locally
```bash
# Terminal 1: backend
mvn -f backend/pom.xml spring-boot:run

# Terminal 2: UI
npm ci --prefix frontend
npm run --prefix frontend dev
```

Open `http://127.0.0.1:5173/`. Vite proxies `/api` to `127.0.0.1:8080` during development.

## Validate
```bash
mvn -f backend/pom.xml clean verify
npm run --prefix frontend check
npm run --prefix frontend test
python scripts/quality/p01_browser_smoke.py
```

The browser integration check requires a packaged backend jar, npm dependencies, installed Chrome and free localhost ports 8080/5173. It verifies a real Spring Boot API JSON response, desktop/mobile render, and backend-outage state. Screenshot artifacts are available through CI.

The API client, platform hook, SVG icon and status component are shared. Future business features must reuse these rather than copying network/retry logic. No user accounts, real scans, JWT, persistent DB or reports are implemented.
