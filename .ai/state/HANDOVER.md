# P08 SDD agent handover

Owner explicitly accepted P07. P08 `feat/p08-plugin-center-sandbox` derives from `feat/p05-organizations-projects` which already includes the merged P06/P07 history; `main` remains unchanged. PR must remain Draft until real Owner Keycloak acceptance.

## One real outcome and screen
Flyway V8 approved plugin registry, project-scoped `plugin:run` permission and immutable execution audit. Plugin Center at `/#plugins` lists the first-party metadata coverage contract, operator Docker readiness, and scoped execution history. GET requires project:read; POST requires plugin:run and CSRF. Request references P07 indexed snapshot, no direct source input.

## Runtime boundary
Docker metadata probe is disabled by default (BLOCKED is persisted). When explicitly enabled, it demands an image whose repository+SHA256 digest is operator-configured, without pulling it. Only fixed first-party python probe, 2 integers P07 metadata, no uploaded source, no user commands, no network/mount, read-only non-root, cap-drop, timeout, CPU/RAM/PID limit. This is a developer sandbox demonstration, not a certified external plugin host or analyzer. No P09/P10/P17 started.

## Verify
Run Maven with Docker Testcontainers and frontend check/test, GitHub Actions P08 and Chromium desktop/mobile. See `docs/acceptance/P08.md`, `docs/guides/P08_LOCAL_WINDOWS.md`, `docs/security/P08_PLUGIN_SANDBOX_THREAT_MODEL.md`. Never claim actual sandbox PASS without an operator-run pinned-image test. Never delete P03–P07 data or local quarantine directory.
