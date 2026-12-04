# P10 external evidence — SonarQube Java and OWASP Dependency-Check

**Status: external evidence connectors implemented, P10 NOT ACCEPTED, P15 NOT ACCEPTED.**
This is not a SonarScanner implementation and not an OWASP Dependency-Check execution worker.
Both integrations persist project-scoped evidence with status `EXTERNAL_UNVERIFIED`.
Neither integration increments Java source coverage or claims the linked snapshot was scanned.

## SonarQube — read-only completed analysis synchronization

A SonarQube Server operator must configure one fixed, approved server and SonarQube project.
This initial adapter deliberately does NOT allow arbitrary URLs or project keys from UI.
Only HTTPS is supported, except explicit loopback HTTP for local development. Redirects
are disabled; the backend never sends source files to SonarQube through this adapter.

On Windows, **in the same PowerShell terminal used to start backend**, set:

```powershell
$env:P10_SONAR_URL = "http://localhost:9000" # development only
$env:P10_SONAR_PROJECT_KEY = "your-existing-sonar-project-key"
$env:P10_SONAR_TOKEN = "<token-from-approved-sonarqube-server>"
$env:P10_SONAR_SNAPSHOT_SHA256 = "<sha256-of-the-p07-indexed-snapshot>"
.\scripts\dev\start-backend.ps1
```

In production use HTTPS and a minimally privileged SonarQube token. Never commit
the token or paste it into chat, browser console, logs or report files.
The snapshot hash acts as an explicit **operator binding only**; it does not prove
the remote Sonar analysis used the same source revision.

To create SonarQube analysis **outside this platform**, use an approved Maven/Gradle
build/scanner workflow. Java typically needs trusted compiled bytecode/classpath
(`sonar.java.binaries`); this platform must not run untrusted project build scripts.
After the external SonarQube analysis is complete, select **SonarQube Java** in Java
Analysis → Công cụ phân tích and click **Đồng bộ SonarQube**. It imports up to
500 issues from the configured project (if more, fails closed); it does not import
or certify a Sonar Quality Gate. Read-only server API `/api/issues/search`
is used; server-specific APIs and licensing must be checked by the operator.

## OWASP Dependency-Check — offline report import (early P15 evidence adapter)

The operator runs an **approved Dependency-Check CLI** separately against
a trusted dependency artifact set using a maintained NVD database. The CLI's
database preparation and NVD API/network access are out of this adapter's scope.
For an environment with an already populated data cache, example:

```powershell
dependency-check.bat --project "Sample Java" --scan "C:\TrustedArtifacts" `
  --format JSON --out "C:\AnalysisEvidence" --noupdate
```

The example does not imply a source-only ZIP has a complete dependency graph.
Use the CLI official documentation to configure NVD API, cache and third-party
analyzer policy. Review external network restrictions, privacy and license.
The result should be `dependency-check-report.json`.

In Java Analysis select **OWASP Dependency-Check**, choose the JSON file,
click **Nhập báo cáo Dependency-Check**. Maximum upload: 2 MB.
Only CVE identifier, dependency file name and severity are retained; vulnerability
descriptions, secret-like raw report content and source snippets are NOT persisted.

An import with 0 findings is **not** a claim that any dependency is safe.
This adapter does not re-run Dependency-Check, update its NVD data or verify
the artifact/source hash. The operator should independently attest provenance.

## API and controls

All routes are project-scoped and require authentication.
Reading needs `project:read`. Import/sync needs `plugin:run` and CSRF.
The existing P07 indexed snapshot must belong to the selected project.

- `GET .../java-analysis/external-engines/{engineId}/config`
- `GET .../java-analysis/external-engines/{engineId}/runs`
- `GET .../java-analysis/external-engines/{engineId}/runs/{runId}/findings`
- `POST .../java-analysis/external-engines/sonarqube/sync`: JSON `{"snapshotId":"..."}`
- `POST .../java-analysis/external-engines/dependency-check/imports?snapshotId=...`:
  raw JSON report with `application/json`.

No scanning worker is started by these APIs. Both reports remain explicitly
separate from AST, PMD, Checkstyle and Semgrep engine scans and from P15
supply-chain acceptance. Do not use either connector as a source-security PASS.

References:
- https://docs.sonarsource.com/sonarqube-server/2026.1/extension-guide/web-api
- https://docs.sonarsource.com/sonarqube-server/analyzing-source-code/languages/java
- https://dependency-check.github.io/DependencyCheck/dependency-check-cli/arguments.html
- https://dependency-check.github.io/DependencyCheck/data/index.html
