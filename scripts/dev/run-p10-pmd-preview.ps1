# P10.2 exploratory source-only PMD scan, NOT connected to P10 API or Quality Gate.
# Requires Docker Desktop Linux containers and an operator-selected digest-pinned image.
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$SourceDirectory,
    [Parameter(Mandatory=$true)][string]$Image,
    [string]$ReportPath = "./p10-pmd-preview.sarif",
    [ValidateSet("Deep","Quickstart")][string]$RulePreset = "Deep",
    [ValidateRange(30,900)][int]$TimeoutSeconds = 180,
    [switch]$ApproveTrustedImage
)
$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest
if (-not $ApproveTrustedImage) {
    throw "Operator approval required: specify -ApproveTrustedImage after inspecting the PMD image."
}
if ($Image -notmatch '^(docker\.io/)?pmdcode/pmd@sha256:[a-f0-9]{64}$') {
    throw "PMD image must be a digest-pinned pmdcode/pmd reference; never execute :latest."
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Start Docker Desktop in Linux container mode first."
}
$source = (Resolve-Path -LiteralPath $SourceDirectory -ErrorAction Stop).ProviderPath
if (-not (Test-Path -LiteralPath $source -PathType Container)) {
    throw "SourceDirectory must be an existing folder containing .java files."
}
if ($source.Contains(",")) { throw "Source path cannot contain commas in Docker mount syntax." }
$javaFiles = @(Get-ChildItem -LiteralPath $source -Recurse -File -Filter "*.java" -ErrorAction Stop)
if ($javaFiles.Count -eq 0) { throw "No .java files found. PMD preview supports Java only." }
if ($javaFiles.Count -gt 2000) { throw "Preview exceeds 2000 Java files." }
$report = [IO.Path]::GetFullPath($ReportPath)
if ([IO.Path]::GetExtension($report) -ne ".sarif") { throw "ReportPath must end in .sarif." }
if (Test-Path -LiteralPath $report) { throw "Report already exists; use a fresh report name." }
$parent = Split-Path -Path $report -Parent
if (-not (Test-Path -LiteralPath $parent -PathType Container)) {
    throw "Report directory does not exist."
}
& docker image inspect $Image *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Pinned PMD image is not installed; pull the approved tag and inspect RepoDigests first."
}
$container = $null
try {
    $mount = "type=bind,source=$source,target=/scan,readonly"
    $rulesFile = (Resolve-Path (Join-Path $PSScriptRoot "../../config/java-analysis/P10_PMD_DEEP_RULESET.xml")).Path
    $rulesMount = "type=bind,source=$rulesFile,target=/rules/p10.xml,readonly"
    $rules = if ($RulePreset -eq "Deep") {
        "/rules/p10.xml"
    } else { "rulesets/java/quickstart.xml" }
    $dockerArgs = @(
        "create", "--pull=never", "--network=none", "--read-only",
        "--cap-drop=ALL", "--security-opt=no-new-privileges",
        "--pids-limit=128", "--memory=1024m", "--cpus=1",
        "--user=65534:65534", "--workdir=/scan",
        "--tmpfs=/tmp:rw,nosuid,size=64m", "--env", "HOME=/tmp",
        "--mount", $mount, "--mount", $rulesMount, $Image, "check", "-d", "/scan",
        "-R", $rules, "-f", "sarif",
        "-r", "/tmp/p10-pmd-preview.sarif", "--no-fail-on-violation"
    )
    $created = & docker @dockerArgs
    if ($LASTEXITCODE -ne 0 -or -not $created) {
        throw "Failed to create isolated PMD container."
    }
    $container = ($created | Select-Object -Last 1).Trim()
    & docker start $container *> $null
    if ($LASTEXITCODE -ne 0) { throw "Cannot start PMD container." }
    $waitJob = Start-Job -ScriptBlock {
        param([string]$id)
        & docker wait $id
    } -ArgumentList $container
    try {
        $completed = Wait-Job -Job $waitJob -Timeout $TimeoutSeconds
        if (-not $completed) {
            Write-Warning "PMD execution timed out. Container will be removed."
            throw "PMD preview timed out; no verified coverage."
        }
        $waitOutput = @(Receive-Job -Job $waitJob -ErrorAction Stop)
        if ($waitOutput.Count -eq 0) {
            throw "PMD container finished without an exit status."
        }
        $exitCode = [string]($waitOutput | Select-Object -Last 1)
    } finally {
        Remove-Job -Job $waitJob -Force -ErrorAction SilentlyContinue
    }
    if ($exitCode -ne "0") {
        Write-Warning "PMD error or parse issue (exit $exitCode): no verified coverage."
        & docker logs --tail=15 $container
        throw "PMD preview failed. Investigate the worker and source input."
    }
    $remoteReport = $container + ":/tmp/p10-pmd-preview.sarif"
    & docker cp $remoteReport $report *> $null
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $report)) {
        throw "PMD completed but did not produce a SARIF report."
    }
    if ((Get-Item -LiteralPath $report).Length -gt 10485760) {
        Remove-Item -LiteralPath $report -Force
        throw "PMD report exceeds 10 MiB preview output limit."
    }
    $sarif = Get-Content -LiteralPath $report -Raw | ConvertFrom-Json
    if ($sarif.version -ne "2.1.0" -or -not $sarif.runs) {
        Remove-Item -LiteralPath $report -Force
        throw "Unrecognized SARIF output."
    }
    $count = 0
    foreach ($run in $sarif.runs) { if ($run.results) { $count += @($run.results).Count } }
    Write-Host "PMD $RulePreset PREVIEW COMPLETED: $count findings; $($javaFiles.Count) local Java files discovered."
    Write-Host "SARIF saved to: $report"
    Write-Host "This does NOT certify P10 completion or integrate PMD into the application."
} finally {
    if ($container) { & docker rm -f $container *> $null }
}
