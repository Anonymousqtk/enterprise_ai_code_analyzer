# P10.2 — PMD Deep Preview on Windows / Docker Desktop

**Status:** standalone engineering preview, NOT integrated into the platform's P10
Run History, Policy P09, file coverage or Quality Gate. Do not label this a
verified P10 enterprise scan. The preview uses real PMD and creates local SARIF.

## 1. Prerequisites

- Docker Desktop running in Linux container mode; the scanned local source
  directory must be accessible to Docker Desktop.
- An existing **local folder of Java source files** (.java). If you only have
  a ZIP, inspect it first and extract it to a local directory. Do not point
  the preview at untrusted filesystem contents without the approved isolation.
- The operator chooses and reviews the PMD Docker image *before* granting
  access to source files. There is no silent image pulling during execution.

## 2. Pin image digest (one-time preparation)

```powershell
docker pull pmdcode/pmd:7.29.0
$image = docker image inspect --format '{{index .RepoDigests 0}}' pmdcode/pmd:7.29.0
$image
```

Verify the output is a lowercase reference like `pmdcode/pmd@sha256:...`
and check its provenance before opting in. A tag alone is NOT permitted as an
execution reference. A digest-pinned reference is required.

## 3. Run a real source-only PMD deep check

```powershell
./scripts/dev/run-p10-pmd-preview.ps1 `
  -SourceDirectory "C:\java-project-src" `
  -Image $image `
  -RulePreset Deep `
  -ReportPath "./p10-pmd-deep.sarif" `
  -ApproveTrustedImage
```

The script calls only the official PMD image selected by digest, with no
network, read-only source mount, no-new-privileges, dropped capabilities,
bounded memory/CPU/PIDs, non-root UID and tmpfs. The container is removed
after the scan. Source is not built or executed. No automatic downloads.

**Deep ruleset includes:** PMD Java errorprone, bestpractices, design,
performance, multithreading and security categories. These checks can be
more informative than the current custom five-rule AST scanner, but still
cannot prove authentication correctness, multi-method taint or actual SQL
execution-plan performance. Some type-sensitive rules require a correct
classpath; results can include false positives and negatives.

Use `-RulePreset Quickstart` for a smaller, faster baseline.

A successful run writes a fresh SARIF file to the operator-chosen path.
Report filenames must be unique to avoid overwriting existing evidence.

## 4. Read the results

Open `p10-pmd-deep.sarif` with any SARIF-capable viewer, or inspect its
`runs[].results[].ruleId`, `message`, and `locations` fields.

```powershell
$report = Get-Content ./p10-pmd-deep.sarif -Raw | ConvertFrom-Json
$report.runs[0].results | Select-Object ruleId, message
```

There are no guarantees that every rule applies to the source's Java version
or that every source file is parsed. A PMD error, invalid SARIF or missing
report is reported as FAILURE, not as an empty successful scan.

## 5. Explicit limitations

- Preview is **not an authenticated API action** and does not write to
  `java_analysis_run`, `java_analysis_finding`, or P09 policies.
- Preview processes **local operator-selected Java files**, not the P06
  quarantined ZIP in the server. Use distinct evidence records; do not merge
  scores with P10 Dashboard.
- End-to-end hardening (strict execution timeout, classpath/build isolation,
  all-or-nothing file coverage, report normalization, reproducible fixture
  benchmarks and tenant audit) remains pending.
- P10.2-B integration into a separate worker plus Policy/Coverage APIs and
  P10.5 owner acceptance are still required. P11 remains blocked.

Official PMD Docker image:
https://hub.docker.com/r/pmdcode/pmd
PMD CLI and SARIF docs:
https://pmd.github.io/pmd/pmd_userdocs_cli_reference.html
https://pmd.github.io/pmd/pmd_userdocs_report_formats.html
