# P01 implementation boundary decision (provisional)

**Status: provisional technical selection, owner architecture signoff pending.**

The user has explicitly authorized proceeding with P01 after P00 work. To avoid indefinite stalling, P01 implements only reversible application-foundation choices:
- Java 21; Spring Boot 4.0.10; Maven; feature-first modular monolith.
- React 19, TypeScript strict, Vite 8, responsive accessible presentation.
- No database connection, no identity provider, no authentication token processing, no source ingestion or analyzer worker.
- Backend binds loopback by default; one public non-sensitive versioned status endpoint plus health-only Actuator.
- Frontend uses a same-origin `/api` Vite dev proxy; in production the reverse proxy must enforce network policy and CORS, not the browser.

This does **not** mark ADR-001 to ADR-007 accepted by the owner. P02 (identity), P03 (authorization), P04 (DB) and P06 (untrusted source execution) remain subject to threat model, tenancy/retention and owner review.

No feature or security guarantee is inferred from a successful P01 build.
