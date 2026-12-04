# P15 operator-only NVD database bootstrap. Never run NVD updates inside scan API.
[CmdletBinding()]
param(
  [string]$ImageTag = "owasp/dependency-check:12.2.2",
  [string]$DataDir = "C:\SecurityData\owasp-dependency-check-v12.2.2",
  [switch]$UpdateDatabase,
  [switch]$ApproveNetworkUpdate,
  [switch]$ApproveImagePull
)
$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

# CVE-2026-6785/6786 URL schema fix is present in 12.2.2.
# 13.0.0 has a separate regression: empty NVD API key breaks updates (#8715).
if ($ImageTag -notmatch '^(?:docker\.io/)?owasp/dependency-check:(\d+\.\d+\.\d+)$') {
  throw "Use an official pinned version tag, not latest or a custom tag."
}
$version = [version]$Matches[1]
if ($version -lt [version]"12.2.2") {
  throw "Old OWASP image has Mozilla CVE URL bug (#8466). Use 12.2.2 or later."
}
if ($version -eq [version]"13.0.0") {
  throw "OWASP 13.0.0 has empty NVD API key regression (#8715). Use 12.2.2 or a later release containing PR #8716."
}
if ($version -ne [version]"12.2.2" -and $DataDir -eq "C:\SecurityData\owasp-dependency-check-v12.2.2") {
  throw "Use a separate -DataDir for versions other than 12.2.2 (incompatible H2 schema)."
}
# .NET Framework in Windows PowerShell 5.1 lacks IsPathFullyQualified.
# Require a drive-absolute or UNC path, never a drive/root-relative path.
if ($DataDir -notmatch '^(?:[A-Za-z]:[\\/]|[\\/]{2}[^\\/]+[\\/][^\\/]+(?:[\\/]|$))') {
  throw "-DataDir must be an absolute path."
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  throw "Docker CLI not found. Start Docker Desktop in Linux containers mode."
}
& docker info --format "{{.ServerVersion}}" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Docker daemon is unavailable." }
if ($ApproveImagePull) {
  & docker pull $ImageTag
  if ($LASTEXITCODE -ne 0) { throw "Could not pull approved OWASP image." }
}
$digest = & docker image inspect --format "{{index .RepoDigests 0}}" $ImageTag
if ($LASTEXITCODE -ne 0 -or
    $digest -notmatch '^(docker\.io/)?owasp/dependency-check@sha256:[a-f0-9]{64}$') {
  throw "Approved digest-pinned OWASP image not found. Use -ApproveImagePull."
}
$digest = $digest.Trim()
if (-not (Test-Path -LiteralPath $DataDir -PathType Container)) {
  New-Item -ItemType Directory -Path $DataDir -Force | Out-Null
}
$directory = (Resolve-Path -LiteralPath $DataDir).ProviderPath
$database = Join-Path $directory "odc.mv.db"

if ($UpdateDatabase) {
  if (-not $ApproveNetworkUpdate) {
    throw "NVD update needs an explicit -ApproveNetworkUpdate (network access and data download)."
  }
  Write-Host "Updating the NVD cache with a separately approved, network-enabled Docker process."
  Write-Host "Dependency-Check uses the image version's H2 schema; do not mix versions."
  $args = @("run","--rm","--pull=never","--network=bridge",
    "--memory=4096m","--cpus=2",
    "--mount","type=bind,source=$directory,target=/data",
    $digest,"--updateonly","--data","/data",
    "--disableCentral","--disableOssIndex","--disableHostedSuppressions")
  & docker @args
  if ($LASTEXITCODE -ne 0) {
    throw "NVD update failed. Verify Internet/NVD rate limits and cache permissions."
  }
}

if (-not (Test-Path -LiteralPath $database -PathType Leaf)) {
  Write-Warning "Cache is not initialized: $database"
  throw "Run again with -UpdateDatabase -ApproveNetworkUpdate (and -ApproveImagePull if necessary)."
}
if ((Get-Item -LiteralPath $database).Length -eq 0) {
  throw "NVD database is empty; update did not complete successfully."
}
$env:P10_DEPENDENCY_CHECK_ENABLED = "true"
$env:P10_DEPENDENCY_CHECK_IMAGE = $digest
$env:P10_DEPENDENCY_CHECK_DATA_DIR = $directory
Write-Host "[READY] OWASP NVD cache present: $database"
Write-Host "[READY] Worker configured for this PowerShell process (digest-pinned image)."
Write-Host "Next: stop old backend, run .\\scripts\\dev\\start-backend.ps1 in THIS shell."
Write-Warning "Cache presence is not freshness or complete dependency coverage attestation."
