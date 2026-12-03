# P01 Platform API

Java 21, Maven, Spring Boot 4.0.10. No database, user accounts or analyzers are wired in this phase.

## Run
```bash
mvn -f backend/pom.xml test
mvn -f backend/pom.xml spring-boot:run
curl -fsS http://127.0.0.1:8080/api/v1/platform/status
curl -fsS http://127.0.0.1:8080/actuator/health
```

The HTTP server binds to loopback by default (set `SERVER_HOST` explicitly for an approved container environment). Actuator exposes health only with no details. No secrets, environment configuration or internal diagnostics are returned by public status.

## Design
Feature-first modular monolith. Initial module: `modules/platform/{api,application}`, plus application entrypoint. Domain/infrastructure folders are created only when code requires them. Preserve API versioning, typed DTOs and UTC time.

The endpoint represents **backend process readiness only**, not scanners, database, source authorization or external providers. P02+ must integrate authorization and tenancy before exposing sensitive resources.
